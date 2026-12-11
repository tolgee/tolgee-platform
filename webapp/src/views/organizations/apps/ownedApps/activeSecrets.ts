import { components } from 'tg.service/apiSchema.generated';

type AppSecretModel = components['schemas']['AppSecretModel'];

// Must match the live-secret rule in AppSecretService.
export const getActiveSecrets = (
  secrets: AppSecretModel[],
  now: number
): AppSecretModel[] =>
  secrets
    .filter(
      (secret) =>
        !secret.revokedAt && (!secret.expiresAt || secret.expiresAt > now)
    )
    .sort((a, b) => b.createdAt - a.createdAt);

export const getLastExpiryIfOnlyExpiringRemain = (
  activeSecrets: AppSecretModel[],
  revokedId: number
): number | undefined => {
  const remaining = activeSecrets.filter((s) => s.id !== revokedId);
  if (remaining.length === 0 || !remaining.every((s) => s.expiresAt)) {
    return undefined;
  }
  return Math.max(...remaining.map((s) => s.expiresAt!));
};
