// @vitest-environment node
import http from 'node:http';
import type { AddressInfo } from 'node:net';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import axios from 'axios';
import axiosPkg from 'axios/package.json';

// Regression for GHSA-35jp-ww65-95wh / CVE-2026-44494: a polluted
// Object.prototype.proxy must not route axios traffic through an attacker proxy.

function listen(handler: http.RequestListener): Promise<http.Server> {
  return new Promise((resolve) => {
    const server = http.createServer(handler);
    server.listen(0, '127.0.0.1', () => resolve(server));
  });
}

const servers: http.Server[] = [];
const proto = Object.prototype as Record<string, unknown>;

beforeEach(() => {
  for (const name of ['HTTP_PROXY', 'http_proxy', 'ALL_PROXY', 'all_proxy']) vi.stubEnv(name, '');
});

afterEach(async () => {
  vi.unstubAllEnvs();
  delete proto.proxy;
  await Promise.all(servers.splice(0).map((s) => new Promise((r) => s.close(r))));
});

describe('axios proxy prototype-pollution gadget (GHSA-35jp-ww65-95wh)', () => {
  it('resolves axios at or above the patched version 1.16.0', () => {
    const [major, minor] = axiosPkg.version.split('.').map(Number);
    expect(major > 1 || (major === 1 && minor >= 16)).toBe(true);
  });

  it('ignores an inherited Object.prototype.proxy', async () => {
    const proxyHits: string[] = [];
    const target = await listen((_req, res) => res.end('origin'));
    const proxy = await listen((req, res) => {
      proxyHits.push(req.url ?? '');
      res.end('attacker');
    });
    servers.push(target, proxy);

    proto.proxy = {
      protocol: 'http',
      host: '127.0.0.1',
      port: (proxy.address() as AddressInfo).port,
    };

    const { port } = target.address() as AddressInfo;
    const res = await axios.get(`http://127.0.0.1:${port}/patients`, {
      adapter: 'http',
      httpAgent: new http.Agent(),
    });

    expect(proxyHits).toEqual([]);
    expect(res.data).toBe('origin');
  });
});
