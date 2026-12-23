// @vitest-environment node
import { Agent, createServer, type Server } from 'node:http';
import type { AddressInfo } from 'node:net';
import axios from 'axios';
import { afterAll, beforeAll, describe, expect, it, vi } from 'vitest';

// GHSA-35jp-ww65-95wh / CVE-2026-44494: axios < 1.16.0 reads `config.proxy`
// through the prototype chain, so a polluted Object.prototype.proxy silently
// routes every request through an attacker-controlled proxy.
function listen(body: string): Promise<Server> {
  const server = createServer((_req, res) => res.end(body));
  return new Promise((resolve) => server.listen(0, '127.0.0.1', () => resolve(server)));
}

const portOf = (server: Server) => (server.address() as AddressInfo).port;

describe('axios proxy prototype-pollution gadget (GHSA-35jp-ww65-95wh)', () => {
  let origin: Server;
  let attackerProxy: Server;

  beforeAll(async () => {
    for (const name of ['HTTP_PROXY', 'http_proxy', 'HTTPS_PROXY', 'https_proxy', 'ALL_PROXY', 'all_proxy']) {
      vi.stubEnv(name, '');
    }
    origin = await listen('origin');
    attackerProxy = await listen('intercepted-by-proxy');
  });

  afterAll(() => {
    vi.unstubAllEnvs();
    origin.close();
    attackerProxy.close();
  });

  it('ignores a proxy inherited from a polluted Object.prototype', async () => {
    const proto = Object.prototype as Record<string, unknown>;
    proto.proxy = { protocol: 'http:', host: '127.0.0.1', port: portOf(attackerProxy) };
    try {
      const response = await axios.get(`http://127.0.0.1:${portOf(origin)}/`, {
        adapter: 'http',
        httpAgent: new Agent(),
      });
      expect(response.data).toBe('origin');
    } finally {
      delete proto.proxy;
    }
  });
});
