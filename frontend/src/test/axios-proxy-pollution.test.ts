// @vitest-environment node
/// <reference types="node" />
import http from 'node:http';
import type { AddressInfo } from 'node:net';
import axios from 'axios';
import { afterEach, describe, expect, it, vi } from 'vitest';

// GHSA-35jp-ww65-95wh / CVE-2026-44494 (and the interceptor variant GHSA-gcfj-64vw-6mp9):
// a polluted Object.prototype.proxy must not reroute axios HTTP traffic through an attacker proxy.
const listen = (server: http.Server) =>
  new Promise<number>((resolve) => server.listen(0, '127.0.0.1', () => resolve((server.address() as AddressInfo).port)));

describe('axios prototype-pollution proxy gadget', () => {
  const servers: http.Server[] = [];
  const proto = Object.prototype as Record<string, unknown>;

  afterEach(async () => {
    delete proto.proxy;
    vi.unstubAllEnvs();
    await Promise.all(servers.map((s) => new Promise((resolve) => s.close(resolve))));
    servers.length = 0;
  });

  const startServers = async () => {
    const hits = { proxy: 0 };
    const target = http.createServer((_req, res) => res.end('target'));
    const rogueProxy = http.createServer((_req, res) => {
      hits.proxy += 1;
      res.end('intercepted');
    });
    servers.push(target, rogueProxy);
    const [targetPort, proxyPort] = await Promise.all([listen(target), listen(rogueProxy)]);
    // Keep a real HTTP(S)_PROXY in the environment from routing the loopback request elsewhere.
    vi.stubEnv('NO_PROXY', '127.0.0.1');
    vi.stubEnv('no_proxy', '127.0.0.1');
    proto.proxy = { protocol: 'http', host: '127.0.0.1', port: proxyPort };
    return { hits, url: `http://127.0.0.1:${targetPort}/` };
  };

  it('ignores an inherited Object.prototype.proxy', async () => {
    const { hits, url } = await startServers();
    const response = await axios.get(url, { adapter: 'http' });
    delete proto.proxy;

    expect(hits.proxy).toBe(0);
    expect(response.data).toBe('target');
  });

  it('ignores an inherited proxy when a request interceptor clones the config', async () => {
    const { hits, url } = await startServers();
    const client = axios.create({ adapter: 'http' });
    client.interceptors.request.use((config) => ({ ...config }));
    const response = await client.get(url);
    delete proto.proxy;

    expect(hits.proxy).toBe(0);
    expect(response.data).toBe('target');
  });
});
