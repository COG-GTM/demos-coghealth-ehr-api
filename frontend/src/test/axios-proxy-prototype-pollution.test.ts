// @vitest-environment node
/// <reference types="node" />
// Regression test for GHSA-35jp-ww65-95wh / CVE-2026-44494: a polluted
// Object.prototype.proxy must not route axios requests through an attacker proxy.
import http from 'node:http';
import type { AddressInfo } from 'node:net';
import axios from 'axios';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

const servers: http.Server[] = [];

function listen(handler: http.RequestListener): Promise<number> {
  const server = http.createServer(handler);
  servers.push(server);
  return new Promise((resolve) => {
    server.listen(0, '127.0.0.1', () => resolve((server.address() as AddressInfo).port));
  });
}

beforeEach(() => {
  for (const name of ['HTTP_PROXY', 'http_proxy', 'ALL_PROXY', 'all_proxy']) vi.stubEnv(name, '');
});

afterEach(async () => {
  vi.unstubAllEnvs();
  delete (Object.prototype as Record<string, unknown>).proxy;
  await Promise.all(servers.splice(0).map((s) => new Promise((r) => s.close(r))));
});

describe('axios proxy prototype pollution (GHSA-35jp-ww65-95wh)', () => {
  it('ignores an inherited Object.prototype.proxy', async () => {
    let proxyHits = 0;
    const targetPort = await listen((_req, res) => res.end('from-target'));
    const proxyPort = await listen((_req, res) => {
      proxyHits += 1;
      res.end('from-attacker-proxy');
    });

    (Object.prototype as Record<string, unknown>).proxy = {
      protocol: 'http',
      host: '127.0.0.1',
      port: proxyPort,
    };

    const response = await axios.get(`http://127.0.0.1:${targetPort}/`, { adapter: 'http' });

    expect(proxyHits).toBe(0);
    expect(response.data).toBe('from-target');
  });
});
