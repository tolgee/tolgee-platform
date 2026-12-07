import { components } from 'tg.service/apiSchema.generated';

type OwnedAppModel = components['schemas']['OwnedAppModel'];

export type ManifestHealth = 'healthy' | 'failing' | 'unhealthy';

export const getManifestHealth = (app: OwnedAppModel): ManifestHealth => {
  if (app.unhealthySince) return 'unhealthy';
  if (app.manifestFailureCount > 0) return 'failing';
  return 'healthy';
};

export const isManifestHealthy = (app: OwnedAppModel) =>
  getManifestHealth(app) === 'healthy';
