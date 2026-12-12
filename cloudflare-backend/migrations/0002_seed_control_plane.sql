-- Seed 4 Trigger Control Tables, Dynamic Platform Rules, and Initial Micro-Zones

INSERT OR REPLACE INTO platform_rules (rule_key, rule_value_json, description, updated_at) VALUES
('walkin_geo_radius_meters', '150', 'Max GPS distance in meters for walk-in QR discount eligibility', 1765500000000),
('instant_cashback_wallet_bps', '300', '3.0% instant ChahWallet cashback on ChahWallet orders', 1765500000000),
('instant_cashback_razorpay_bps', '200', '2.0% instant discount on direct Razorpay orders', 1765500000000),
('chahcoins_reward_bps', '250', '2.5% cross-tapri ChahCoins reward rate', 1765500000000),
('reward_pool_bps', '100', '1.0% allocated to Month-End ChahSamrat & Golden Kulhad pool', 1765500000000),
('commission_slabs_json', '[{"maxOrders":30,"bps":800},{"maxOrders":75,"bps":500},{"maxOrders":99999,"bps":200}]', 'Progressive daily vendor commission slabs (8% -> 5% -> 2%)', 1765500000000),
('max_discounted_visits_per_vendor_day', '2', 'Anti-fraud cap on discounted orders per customer per vendor per day', 1765500000000),
('min_order_paise_for_points', '3000', 'Minimum ₹30 order required to earn ChahCoins and leaderboard points', 1765500000000),
('vendor_wallet_referral_bonus_paise', '2000', '₹20 instant vendor bonus when a walk-in completes first ₹300+ ChahWallet top-up', 1765500000000),
('group_delivery_enabled', 'false', 'Phase 2 group delivery feature flag (strictly >= ₹250)', 1765500000000),
('group_delivery_min_paise', '25000', 'Minimum ₹250 for Phase 2 profit-protected group orders', 1765500000000),
('promo_banners_json', '[{"id":"bnr_wallet","title":"Load ₹300 ChahWallet, Get 3% Instant + 2x Streaks","subtitle":"1-sec counter checkout • ₹0 gateway fee","badge":"CHAHWALLET"},{"id":"bnr_combo","title":"Kadhai Combo: Kulhad Chai + 2 Hot Samosas ₹55","subtitle":"Skip the 5 PM line with Digital Token #A42","badge":"HOT COMBO"}]', 'Server-driven home banners', 1765500000000);

-- Triggers Master
INSERT OR REPLACE INTO triggers_master (trigger_code, name, description, is_active, rollback_strategy) VALUES
('TRG_WALKIN_ORDER_PAY', 'Walk-In & Pre-Order Checkout Saga', '7-step atomic checkout with GPS proximity, stock lock, slab calc, payment verify, token gen, leaderboard, and settlement credit', 1, 'SAGA_REVERSE'),
('TRG_WALLET_TOPUP', 'ChahWallet Prepaid Top-Up', 'Verifies Razorpay top-up signature, credits integer-paise ChahWallet, and awards vendor onboarding bonus if applicable', 1, 'SAGA_REVERSE'),
('TRG_FRESH_BATCH_ALERT', 'Fresh Samosa Batch Local Broadcast', 'Publishes hot-out-of-kadhai alert to D1, purges zone cache, and broadcasts to VendorTokenBoardDO WebSockets', 1, 'NONE');

-- Services Registry
INSERT OR REPLACE INTO services_registry (service_code, handler_key, description, timeout_ms, max_retries, is_critical, supports_rollback) VALUES
('SVC_GEO_PROXIMITY', 'GeoProximityCheck', 'Validates 150m Haversine proximity for walk-in QR discount eligibility', 1500, 0, 1, 0),
('SVC_ATOMIC_STOCK_LOCK', 'AtomicStockLock', 'Atomically decrements menu_items.stock_qty and inserts 5-min stock lock', 3000, 1, 1, 1),
('SVC_FRAUD_SLAB_CALC', 'FraudSlabAndDiscountCalc', 'Blocks self-orders/collusion, computes progressive daily vendor slab & split rewards', 2500, 0, 1, 0),
('SVC_PAYMENT_VERIFY', 'RazorpayOrWalletVerify', 'Atomically deducts ChahWallet paise or verifies Razorpay HMAC-SHA256 payment', 5000, 1, 1, 1),
('SVC_PICKUP_TOKEN_GEN', 'PickupTokenGenerate', 'Generates HungerBox-style 4-char token (#A42) and persists immutable order + items', 3000, 1, 1, 1),
('SVC_LEADERBOARD_CREDIT', 'LeaderboardAndCupCredit', 'Updates monthly ChahSamrat customer points, streak, vendor rank & free cup milestones', 2500, 0, 0, 0),
('SVC_RECEIPT_SETTLE_WS', 'AsyncReceiptSettlementAndWS', 'Posts vendor EOD settlement ledger entry, broadcasts DO WebSocket, emails Resend receipt', 4000, 0, 0, 0),
('SVC_WALLET_TOPUP_CREDIT', 'WalletTopupCredit', 'Verifies Razorpay top-up & atomically credits user ChahWallet ledger', 4000, 1, 1, 0),
('SVC_VENDOR_REFERRAL_BONUS', 'VendorReferralBonus', 'Credits ₹20 onboarding bonus to referring tapri on customer first ₹300+ top-up', 2500, 0, 0, 0),
('SVC_FRESH_BATCH_PUSH', 'FreshBatchBroadcast', 'Saves fresh batch alert & broadcasts real-time heat ticker via Durable Object', 3000, 0, 1, 0);

-- Ordered Trigger-to-Service Pipelines (Editable Live in Ops Console!)
INSERT OR REPLACE INTO trigger_service_pipeline (id, trigger_code, service_code, step_order, is_enabled, config_json) VALUES
('stp_order_1', 'TRG_WALKIN_ORDER_PAY', 'SVC_GEO_PROXIMITY', 1, 1, '{"fallbackToPreorderIfDenied":true}'),
('stp_order_2', 'TRG_WALKIN_ORDER_PAY', 'SVC_ATOMIC_STOCK_LOCK', 2, 1, '{"lockTtlSeconds":300}'),
('stp_order_3', 'TRG_WALKIN_ORDER_PAY', 'SVC_FRAUD_SLAB_CALC', 3, 1, '{"enforceSelfOrderBlock":true}'),
('stp_order_4', 'TRG_WALKIN_ORDER_PAY', 'SVC_PAYMENT_VERIFY', 4, 1, '{"allowWallet":true,"allowRazorpay":true}'),
('stp_order_5', 'TRG_WALKIN_ORDER_PAY', 'SVC_PICKUP_TOKEN_GEN', 5, 1, '{"prefixPool":"ABCDEFGHJKLMNPQRSTUVWXYZ"}'),
('stp_order_6', 'TRG_WALKIN_ORDER_PAY', 'SVC_LEADERBOARD_CREDIT', 6, 1, '{"pointsPer10Inr":5}'),
('stp_order_7', 'TRG_WALKIN_ORDER_PAY', 'SVC_RECEIPT_SETTLE_WS', 7, 1, '{"sendEmail":true}'),
('stp_topup_1', 'TRG_WALLET_TOPUP', 'SVC_WALLET_TOPUP_CREDIT', 1, 1, '{"minTopupPaise":10000}'),
('stp_topup_2', 'TRG_WALLET_TOPUP', 'SVC_VENDOR_REFERRAL_BONUS', 2, 1, '{"minQualifyingTopupPaise":30000}'),
('stp_batch_1', 'TRG_FRESH_BATCH_ALERT', 'SVC_FRESH_BATCH_PUSH', 1, 1, '{"ttlMinutes":20}');

-- Initial Micro-Zones
INSERT OR REPLACE INTO micro_zones (id, name, city, center_lat, center_lng, radius_meters, is_serviceable, tagline) VALUES
('zone_blr_hsr', 'HSR Sector 2 Tech Strip', 'Bengaluru', 12.9121, 77.6446, 2000, 1, '4 verified tapris • 2 min avg walk'),
('zone_del_mukherjee', 'Mukherjee Nagar Study Hub', 'Delhi', 28.7075, 77.2116, 1800, 1, 'Coaching hub chai & hot samosa strip'),
('zone_pun_hinjewadi', 'Hinjewadi Phase 1 Gate', 'Pune', 18.5913, 73.7389, 2200, 1, 'IT Park rush-hour token pickup lane');
