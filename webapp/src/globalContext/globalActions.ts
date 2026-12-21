import { components } from 'tg.service/apiSchema.generated';
import type { useGlobalActions } from './GlobalContext';

export const globalContext = {
  actions: undefined as ReturnType<typeof useGlobalActions> | undefined,
  authInfo: undefined as components['schemas']['AuthInfoModel'] | undefined,
};
