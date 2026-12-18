import { detectPasskeyDevice } from 'tg.component/security/passkeys/passkeyDevice';

export type UserAgentDisplay = {
  label: string;
  title?: string;
};

const RAW_MAX_LENGTH = 40;

export function getUserAgentDisplay(userAgent: string): UserAgentDisplay {
  const device = detectPasskeyDevice({ userAgent });

  if (device) {
    return {
      label: device.os ? `${device.browser} · ${device.os}` : device.browser,
    };
  }

  const raw = userAgent.trim();
  return {
    label:
      raw.length > RAW_MAX_LENGTH ? `${raw.slice(0, RAW_MAX_LENGTH)}…` : raw,
    title: raw,
  };
}
