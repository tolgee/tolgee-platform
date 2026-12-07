import { Box, Chip, Typography } from '@mui/material';
import { T } from '@tolgee/react';

import { components } from 'tg.service/apiSchema.generated';
import { useShortDateTimeFormatter } from 'tg.views/organizations/apps/ownedApps/useShortDateTimeFormatter';
import { getManifestHealth } from 'tg.views/organizations/apps/ownedApps/manifestHealth';

type OwnedAppModel = components['schemas']['OwnedAppModel'];

type Props = {
  app: OwnedAppModel;
};

const FailureKindLabel = ({ kind }: { kind?: string }) => {
  if (kind === 'UNREACHABLE') {
    return (
      <T
        keyName="owned_apps_manifest_unreachable"
        defaultValue="Manifest unreachable"
      />
    );
  }
  if (kind === 'INVALID') {
    return (
      <T
        keyName="owned_apps_manifest_invalid"
        defaultValue="Manifest invalid"
      />
    );
  }
  return (
    <T
      keyName="owned_apps_manifest_failing"
      defaultValue="Manifest check failing"
    />
  );
};

export const AppManifestFailureDetails = ({ app }: Props) => {
  const format = useShortDateTimeFormatter();

  const health = getManifestHealth(app);

  return (
    <Box
      display="grid"
      gap={0.5}
      data-cy="owned-app-manifest-failure-details"
      data-cy-health={health}
    >
      <Box>
        <Chip
          size="small"
          color={health === 'unhealthy' ? 'error' : 'warning'}
          label={<FailureKindLabel kind={app.manifestLastFailureKind} />}
        />
      </Box>

      {health === 'unhealthy' && (
        <Typography variant="caption" color="error">
          <T
            keyName="owned_apps_manifest_unhealthy_since"
            defaultValue="Unhealthy since {date}. The app keeps working; this only means its manifest checks are failing."
            params={{ date: format(app.unhealthySince!) }}
          />
        </Typography>
      )}

      {app.manifestFailureCount > 0 && (
        <Typography variant="caption" color="text.secondary">
          <T
            keyName="owned_apps_manifest_failure_count"
            defaultValue="{count, plural, one {# failed check in a row} other {# failed checks in a row}}, first failed {date}"
            params={{
              count: app.manifestFailureCount,
              date: app.manifestFirstFailedAt
                ? format(app.manifestFirstFailedAt)
                : '',
            }}
          />
        </Typography>
      )}

      {app.manifestFailureCount > 0 && app.manifestLastError && (
        <Typography variant="caption" color="text.secondary">
          <T
            keyName="owned_apps_manifest_last_error"
            defaultValue="Last error: {error}"
            params={{ error: app.manifestLastError }}
          />
        </Typography>
      )}
    </Box>
  );
};
