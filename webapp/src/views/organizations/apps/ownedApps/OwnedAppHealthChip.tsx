import { Tooltip, styled } from '@mui/material';
import { T } from '@tolgee/react';

import { components } from 'tg.service/apiSchema.generated';
import { useShortDateTimeFormatter } from 'tg.views/organizations/apps/ownedApps/useShortDateTimeFormatter';
import { StatusBadge } from 'tg.component/common/StatusBadge';
import { isManifestHealthy } from 'tg.views/organizations/apps/ownedApps/manifestHealth';

type OwnedAppModel = components['schemas']['OwnedAppModel'];

type Props = {
  app: OwnedAppModel;
};

const StyledDot = styled('span')`
  width: 7px;
  height: 7px;
  border-radius: 50%;
  flex: none;
  background: currentColor;
`;

export const OwnedAppHealthChip = ({ app }: Props) => {
  const format = useShortDateTimeFormatter();

  const healthy = isManifestHealthy(app);

  const tooltip = healthy ? (
    app.manifestLastCheckedAt ? (
      <T
        keyName="owned_app_health_last_checked"
        defaultValue="Manifest last checked {date}"
        params={{ date: format(app.manifestLastCheckedAt) }}
      />
    ) : (
      <T
        keyName="owned_app_health_not_checked"
        defaultValue="Manifest not checked yet"
      />
    )
  ) : (
    <T
      keyName="owned_app_health_failing_tooltip"
      defaultValue="Last checked {date}. {error}"
      params={{
        date: app.manifestLastCheckedAt
          ? format(app.manifestLastCheckedAt)
          : '—',
        error: app.manifestLastError ?? '',
      }}
    />
  );

  return (
    <Tooltip title={tooltip}>
      <StatusBadge
        tone={healthy ? 'success' : 'error'}
        icon={<StyledDot />}
        data-cy="owned-app-health-chip"
        data-cy-healthy={String(healthy)}
      >
        {healthy ? (
          <T keyName="owned_app_health_healthy" defaultValue="Healthy" />
        ) : (
          <T
            keyName="owned_app_health_not_healthy"
            defaultValue="Not healthy"
          />
        )}
      </StatusBadge>
    </Tooltip>
  );
};
