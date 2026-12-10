type UserAgentBrand = { brand: string; version?: string };

type UserAgentData = {
  brands?: UserAgentBrand[];
  platform?: string;
};

export type PasskeyDeviceSource = {
  userAgentData?: UserAgentData;
  userAgent?: string;
};

export type PasskeyDevice = {
  browser: string;
  os?: string;
};

const BRANDS: Record<string, string> = {
  'Google Chrome': 'Chrome',
  'Microsoft Edge': 'Edge',
  Opera: 'Opera',
  'Opera GX': 'Opera',
  Brave: 'Brave',
  Vivaldi: 'Vivaldi',
  'Samsung Internet': 'Samsung Internet',
  Yandex: 'Yandex',
  Chromium: 'Chromium',
};

const PLATFORMS: Record<string, string> = {
  macOS: 'macOS',
  Windows: 'Windows',
  Linux: 'Linux',
  Android: 'Android',
  'Chrome OS': 'ChromeOS',
  ChromeOS: 'ChromeOS',
  iOS: 'iPhone',
};

const UA_BROWSERS: [RegExp, string][] = [
  [/\bEdg(e|A|iOS)?\//, 'Edge'],
  [/\b(OPR|OPiOS)\//, 'Opera'],
  [/\bSamsungBrowser\//, 'Samsung Internet'],
  [/\bVivaldi\//, 'Vivaldi'],
  [/\bYaBrowser\//, 'Yandex'],
  [/\b(Firefox|FxiOS)\//, 'Firefox'],
  [/\bCriOS\//, 'Chrome'],
  [/\bChrome\//, 'Chrome'],
  [/\bChromium\//, 'Chromium'],
  [/\bVersion\/[\d.]+.*\bSafari\//, 'Safari'],
];

const UA_PLATFORMS: [RegExp, string][] = [
  [/\biPhone\b/, 'iPhone'],
  [/\biPad\b/, 'iPad'],
  [/\bAndroid\b/, 'Android'],
  [/\bWindows\b/, 'Windows'],
  [/\bCrOS\b/, 'ChromeOS'],
  [/\b(Macintosh|Mac OS X)\b/, 'macOS'],
  [/\bLinux\b/, 'Linux'],
];

export function detectPasskeyDevice(
  source: PasskeyDeviceSource
): PasskeyDevice | undefined {
  const fromHints = fromUserAgentData(source.userAgentData);
  const fromUa = fromUserAgent(source.userAgent);
  const browser = fromHints.browser ?? fromUa.browser;
  if (!browser) {
    return undefined;
  }
  return { browser, os: fromHints.os ?? fromUa.os };
}

export function currentPasskeyDevice(): PasskeyDevice | undefined {
  if (typeof navigator === 'undefined') {
    return undefined;
  }
  return detectPasskeyDevice({
    userAgentData: (navigator as { userAgentData?: UserAgentData })
      .userAgentData,
    userAgent: navigator.userAgent,
  });
}

function fromUserAgentData(data: UserAgentData | undefined) {
  const names = (data?.brands ?? [])
    .map(({ brand }) => BRANDS[brand])
    .filter((name): name is string => Boolean(name));
  const browser = names.find((name) => name !== 'Chromium') ?? names[0];
  const os = data?.platform ? PLATFORMS[data.platform] : undefined;
  return { browser, os };
}

function fromUserAgent(userAgent: string | undefined) {
  if (!userAgent) {
    return { browser: undefined, os: undefined };
  }
  return {
    browser: UA_BROWSERS.find(([pattern]) => pattern.test(userAgent))?.[1],
    os: UA_PLATFORMS.find(([pattern]) => pattern.test(userAgent))?.[1],
  };
}
