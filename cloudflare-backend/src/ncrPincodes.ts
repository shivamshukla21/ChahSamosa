import { AppHttpError } from './types';

export type NcrZoneId =
  | 'zone_delhi'
  | 'zone_gurugram'
  | 'zone_noida'
  | 'zone_greater_noida'
  | 'zone_ghaziabad';

export interface ValidatedPincodeResult {
  pincode: string;
  zoneId: NcrZoneId;
  zoneName: string;
  localityName: string;
  district: string;
  source: 'INDIA_POST' | 'NCR_RANGE_FALLBACK';
}

const ZONE_META: Record<
  NcrZoneId,
  {
    name: string;
    districtKeywords: string[];
    defaultDistrict: string;
    ranges: Array<[number, number]>;
    extraPincodes?: Set<number>;
  }
> = {
  zone_delhi: {
    name: 'Delhi',
    districtKeywords: ['delhi', 'new delhi'],
    defaultDistrict: 'Delhi',
    ranges: [[110001, 110097]],
  },
  zone_gurugram: {
    name: 'Gurugram',
    districtKeywords: ['gurgaon', 'gurugram'],
    defaultDistrict: 'Gurugram',
    ranges: [
      [122001, 122052],
      [122101, 122506],
    ],
  },
  zone_noida: {
    name: 'Noida',
    districtKeywords: ['gautam buddha nagar', 'noida'],
    defaultDistrict: 'Gautam Buddha Nagar',
    ranges: [[201301, 201318]],
  },
  zone_greater_noida: {
    name: 'Greater Noida',
    districtKeywords: ['gautam buddha nagar', 'greater noida'],
    defaultDistrict: 'Gautam Buddha Nagar',
    ranges: [
      [201306, 201318],
      [203201, 203209],
    ],
  },
  zone_ghaziabad: {
    name: 'Ghaziabad',
    districtKeywords: ['ghaziabad'],
    defaultDistrict: 'Ghaziabad',
    ranges: [
      [201001, 201020],
      [201102, 201206],
    ],
  },
};

export function isValidNcrZoneId(zoneId: string): zoneId is NcrZoneId {
  return zoneId in ZONE_META;
}

/**
 * Delhi NCR geographic bounding box covering Delhi, Gurugram, Noida, Greater Noida & Ghaziabad.
 */
export function isValidNcrCoordinate(lat: number, lng: number): boolean {
  return (
    Number.isFinite(lat) &&
    Number.isFinite(lng) &&
    lat >= 28.1 &&
    lat <= 29.05 &&
    lng >= 76.7 &&
    lng <= 77.8
  );
}

function matchesLocalRange(pincodeNum: number, zoneId: NcrZoneId): boolean {
  const meta = ZONE_META[zoneId];
  if (meta.extraPincodes?.has(pincodeNum)) return true;
  return meta.ranges.some(([min, max]) => pincodeNum >= min && pincodeNum <= max);
}

interface IndiaPostResponseItem {
  Status?: string;
  PostOffice?: Array<{
    Name?: string;
    District?: string;
    Block?: string;
    State?: string;
  }>;
}

export async function validateNcrPincode(
  rawPincode: string,
  zoneId: string,
): Promise<ValidatedPincodeResult> {
  const pincode = rawPincode.replace(/\D/g, '');
  if (!/^\d{6}$/.test(pincode)) {
    throw new AppHttpError(
      400,
      'INVALID_PINCODE_FORMAT',
      'Invalid Pincode',
      'Enter a valid 6-digit Delhi NCR pincode (e.g., 110001, 122002, 201301).',
    );
  }
  if (!isValidNcrZoneId(zoneId)) {
    throw new AppHttpError(
      400,
      'INVALID_NCR_ZONE',
      'Unsupported Zone',
      'Phase 1 currently supports Delhi, Gurugram, Noida, Greater Noida, and Ghaziabad only.',
    );
  }

  const pincodeNum = Number(pincode);
  const meta = ZONE_META[zoneId];

  // 1. Live India Post lookup with tight timeout (3.5s) for official locality & district verification
  try {
    const resp = await fetch(`https://api.postalpincode.in/pincode/${pincode}`, {
      signal: AbortSignal.timeout(3500),
      headers: { Accept: 'application/json' },
    });
    if (resp.ok) {
      const data = (await resp.json()) as IndiaPostResponseItem[];
      const entry = Array.isArray(data) ? data[0] : undefined;
      if (entry?.Status === 'Success' && Array.isArray(entry.PostOffice) && entry.PostOffice.length > 0) {
        const office = entry.PostOffice[0];
        const district = (office.District ?? '').trim();
        const districtLower = district.toLowerCase();
        const name = (office.Name ?? office.Block ?? meta.name).trim();
        const districtMatches = meta.districtKeywords.some((kw) => districtLower.includes(kw));
        if (!districtMatches && !matchesLocalRange(pincodeNum, zoneId)) {
          throw new AppHttpError(
            400,
            'PINCODE_ZONE_MISMATCH',
            'Pincode Outside Selected Zone',
            `Pincode ${pincode} belongs to ${district || 'another area'}, not ${meta.name}. Select the matching Delhi NCR zone.`,
          );
        }
        return {
          pincode,
          zoneId,
          zoneName: meta.name,
          localityName: name.slice(0, 64),
          district: (district || meta.defaultDistrict).slice(0, 64),
          source: 'INDIA_POST',
        };
      }
      if (entry?.Status === 'Error') {
        throw new AppHttpError(
          400,
          'PINCODE_NOT_FOUND',
          'Unknown Pincode',
          `Pincode ${pincode} is not a recognized Indian postal code.`,
        );
      }
    }
  } catch (err) {
    if (err instanceof AppHttpError) throw err;
    // Network timeout or India Post outage -> fall through to deterministic NCR range check
  }

  // 2. Deterministic Delhi NCR range fallback
  if (!matchesLocalRange(pincodeNum, zoneId)) {
    throw new AppHttpError(
      400,
      'PINCODE_OUTSIDE_NCR_ZONE',
      'Invalid NCR Pincode',
      `Pincode ${pincode} does not belong to ${meta.name} (Delhi NCR Phase 1).`,
    );
  }

  return {
    pincode,
    zoneId,
    zoneName: meta.name,
    localityName: `${meta.name} ${pincode}`,
    district: meta.defaultDistrict,
    source: 'NCR_RANGE_FALLBACK',
  };
}
