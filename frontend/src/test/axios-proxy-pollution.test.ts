// @vitest-environment node
/// <reference types="node" />
import http from 'node:http';
import type { AddressInfo } from 'node:net';
import axios from 'axios';
import { afterEach, describe, expect, it } from 'vitest';

// GHSA-35jp-ww65-95wh / CVE-2026-44494: a polluted Object.prototype.proxy must not
// reroute axios HTTP traffic through an attacker-controlled proxy.
const listen = (server: http.Server) =>
  new Promise<number>((resolve) => server.listen(0, '127.0.0.1', () => resolve((server.address() as AddressInfo).port)));

describe('axios prototype-pollution proxy gadget', () => {
  const servers: http.Server[] = [];
  const proto = Object.prototype as Record<string, unknown>;

  afterEach(async () => {
    delete proto.proxy;
    await Promise.all(servers.map((s) => new Promise((resolve) => s.close(resolve))));
    servers.length = 0;
  });

  it('ignores an inherited Object.prototype.proxy', async () => {
    let proxyHits = 0;
    const target = http.createServer((_req, res) => res.end('target'));
    const rogueProxy = http.createServer((_req, res) => {
      proxyHits += 1;
      res.end('intercepted');
    });
    servers.push(target, rogueProxy);
    const [targetPort, proxyPort] = await Promise.all([listen(target), listen(rogueProxy)]);

    proto.proxy = { protocol: 'http', host: '127.0.0.1', port: proxyPort };
    const response = await axios.get(`http://127.0.0.1:${targetPort}/`, { adapter: 'http' });
    delete proto.proxy;

    expect(proxyHits).toBe(0);
    expect(response.data).toBe('target');
  });
});
