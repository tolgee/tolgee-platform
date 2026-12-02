import {
  useConfig,
  useIsEmailVerified,
  useIsSsoMigrationRequired,
} from 'tg.globalContext/helpers';

export const usePasskeysAvailableForUser = () => {
  const config = useConfig();
  const isEmailVerified = useIsEmailVerified();
  const isSsoMigrationRequired = useIsSsoMigrationRequired();
  return Boolean(
    config.passkeysEnabled && isEmailVerified && !isSsoMigrationRequired
  );
};
