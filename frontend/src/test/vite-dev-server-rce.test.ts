import { describe, expect, it } from 'vitest';
import { version } from 'vite/package.json';

// GHSA-p4f5-76q4-ffq7: Vite dev server RCE, fixed in 7.3.8 for the 7.x line.
const PATCHED = [7, 3, 8];

describe('GHSA-p4f5-76q4-ffq7', () => {
  it(`resolves vite at or above ${PATCHED.join('.')}`, () => {
    const [major, minor, patch] = version.split('-')[0].split('.').map(Number);
    const installed = major * 1e6 + minor * 1e3 + patch;
    const fixed = PATCHED[0] * 1e6 + PATCHED[1] * 1e3 + PATCHED[2];
    expect(installed).toBeGreaterThanOrEqual(fixed);
  });
});
