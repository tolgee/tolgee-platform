import { describe, expect, it } from 'vitest';
import { detectPasskeyDevice } from 'tg.component/security/passkeys/passkeyDevice';

const UA = {
  chromeMac:
    'Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36',
  safariMac:
    'Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.1 Safari/605.1.15',
  safariIphone:
    'Mozilla/5.0 (iPhone; CPU iPhone OS 18_1 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.1 Mobile/15E148 Safari/604.1',
  chromeIphone:
    'Mozilla/5.0 (iPhone; CPU iPhone OS 18_1 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) CriOS/131.0.6778.73 Mobile/15E148 Safari/604.1',
  edgeWindows:
    'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36 Edg/131.0.0.0',
  firefoxLinux:
    'Mozilla/5.0 (X11; Linux x86_64; rv:133.0) Gecko/20100101 Firefox/133.0',
  chromeAndroid:
    'Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36',
};

describe('passkey device from the user agent string', () => {
  it.each([
    [UA.chromeMac, 'Chrome', 'macOS'],
    [UA.safariMac, 'Safari', 'macOS'],
    [UA.safariIphone, 'Safari', 'iPhone'],
    [UA.chromeIphone, 'Chrome', 'iPhone'],
    [UA.edgeWindows, 'Edge', 'Windows'],
    [UA.firefoxLinux, 'Firefox', 'Linux'],
    [UA.chromeAndroid, 'Chrome', 'Android'],
  ])('%s', (userAgent, browser, os) => {
    expect(detectPasskeyDevice({ userAgent })).toEqual({ browser, os });
  });

  it('is unknown for an unrecognised user agent', () => {
    expect(detectPasskeyDevice({ userAgent: 'curl/8.4.0' })).toBeUndefined();
    expect(detectPasskeyDevice({})).toBeUndefined();
  });
});

describe('passkey device from client hints', () => {
  it('ignores GREASE brands and prefers the specific brand over Chromium', () => {
    expect(
      detectPasskeyDevice({
        userAgentData: {
          brands: [
            { brand: 'Not A(Brand', version: '8' },
            { brand: 'Chromium', version: '131' },
            { brand: 'Microsoft Edge', version: '131' },
          ],
          platform: 'Windows',
        },
        userAgent: UA.edgeWindows,
      })
    ).toEqual({ browser: 'Edge', os: 'Windows' });
  });

  it('falls back to Chromium when no other brand is known', () => {
    expect(
      detectPasskeyDevice({
        userAgentData: {
          brands: [
            { brand: 'Chromium', version: '131' },
            { brand: 'Not_A Brand', version: '24' },
          ],
          platform: 'Linux',
        },
      })
    ).toEqual({ browser: 'Chromium', os: 'Linux' });
  });

  it('uses the user agent string for what the hints do not tell', () => {
    expect(
      detectPasskeyDevice({
        userAgentData: { brands: [{ brand: 'Not?A_Brand', version: '99' }] },
        userAgent: UA.chromeMac,
      })
    ).toEqual({ browser: 'Chrome', os: 'macOS' });
  });
});
