import { components } from 'tg.service/apiSchema.generated';

type ProviderModel = components['schemas']['LlmProviderSimpleModel'];

export const getProviderHosting = (
  provider: Pick<ProviderModel, 'operatedBy' | 'hostedIn'>
) => [provider.operatedBy, provider.hostedIn].filter(Boolean).join(' · ');
