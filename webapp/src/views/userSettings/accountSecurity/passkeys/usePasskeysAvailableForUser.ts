import {
  useConfig,
  useIsBeingImpersonated,
  useIsEmailVerified,
  useIsSsoMigrationRequired,
} from 'tg.globalContext/helpers';

export const usePasskeysAvailableForUser = () => {
  const config = useConfig();
  const isEmailVerified = useIsEmailVerified();
  const isSsoMigrationRequired = useIsSsoMigrationRequired();
  const isBeingImpersonated = useIsBeingImpersonated();
  return Boolean(
    config.passkeysEnabled &&
      isEmailVerified &&
      !isSsoMigrationRequired &&
      !isBeingImpersonated
  );
};
