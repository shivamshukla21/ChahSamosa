import { DurableObject } from 'cloudflare:workers';
import type { Env } from './types';

/**
 * Hibernatable WebSocket Durable Object — one instance per vendor_id.
 * Broadcasts live HungerBox-style token transitions (NEW -> FRYING -> READY -> SERVED)
 * and "Fresh Batch Frying Now!" alerts without polling or idle DO duration billing.
 */
export class VendorTokenBoardDO extends DurableObject<Env> {
  async fetch(request: Request): Promise<Response> {
    const url = new URL(request.url);

    // Internal broadcast endpoint triggered by Worker API or Saga pipeline
    if (request.method === 'POST' && url.pathname === '/broadcast') {
      const eventPayload = await request.text();
      const sockets = this.ctx.getWebSockets();
      for (const ws of sockets) {
        try {
          ws.send(eventPayload);
        } catch {
          try {
            ws.close(1011, 'Broadcast delivery failed');
          } catch {
            // ignore closed socket
          }
        }
      }
      return Response.json({ delivered: sockets.length });
    }

    // Client WebSocket upgrade
    const upgradeHeader = request.headers.get('Upgrade');
    if (upgradeHeader?.toLowerCase() === 'websocket') {
      const pair = new WebSocketPair();
      const [client, server] = Object.values(pair);
      const roleTag = url.searchParams.get('role') ?? 'CUSTOMER';
      this.ctx.acceptWebSocket(server, [roleTag]);
      server.send(
        JSON.stringify({
          type: 'CONNECTED',
          role: roleTag,
          connectedAt: Date.now(),
        }),
      );
      return new Response(null, { status: 101, webSocket: client });
    }

    return new Response('Expected WebSocket upgrade or /broadcast POST', { status: 400 });
  }

  async webSocketMessage(ws: WebSocket, message: string | ArrayBuffer): Promise<void> {
    if (typeof message === 'string' && message === 'PING') {
      ws.send(JSON.stringify({ type: 'PONG', ts: Date.now() }));
    }
  }

  async webSocketClose(ws: WebSocket): Promise<void> {
    try {
      ws.close();
    } catch {
      // already closed
    }
  }
}
