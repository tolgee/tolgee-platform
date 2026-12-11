import {
  Box,
  Button,
  Link as MuiLink,
  Typography,
  styled,
} from '@mui/material';
import { Link } from 'react-router-dom';
import { T } from '@tolgee/react';

import { components } from 'tg.service/apiSchema.generated';
import { AppAvatar } from 'tg.component/apps/AppAvatar';
import { AppInfoHint } from 'tg.component/apps/AppInfoHint';
import { OwnedAppHealthChip } from 'tg.views/organizations/apps/ownedApps/OwnedAppHealthChip';
import { StyledMetaLine } from 'tg.views/organizations/apps/ownedApps/CredentialRow';
import { getManifestHealth } from 'tg.views/organizations/apps/ownedApps/manifestHealth';

type OwnedAppModel = components['schemas']['OwnedAppModel'];

const StyledItemMeta = styled('div')`
  flex: 1;
  min-width: 0;
  display: grid;
  gap: ${({ theme }) => theme.spacing(0.25)};
`;

const StyledAttentionLine = styled('div')`
  display: flex;
  align-items: center;
  gap: ${({ theme }) => theme.spacing(0.75)};
  margin-top: ${({ theme }) => theme.spacing(0.75)};
  color: ${({ theme }) => theme.palette.error.main};
  font-size: 13px;
  font-weight: 500;
`;

const StyledDot = styled('span')`
  width: 7px;
  height: 7px;
  border-radius: 50%;
  flex: none;
  background: ${({ theme }) => theme.palette.error.main};
`;

type Props = {
  app: OwnedAppModel;
  detailLink: string;
};

export const OwnedAppListItem = ({ app, detailLink }: Props) => (
  <>
    <AppAvatar icon={app.icon} name={app.name} appId={app.appId} />
    <StyledItemMeta>
      <Box display="flex" alignItems="center" gap={1} minWidth={0}>
        <Typography variant="subtitle1" noWrap>
          {app.name}
        </Typography>
        <OwnedAppHealthChip app={app} />
      </Box>
      <StyledMetaLine>
        <span>
          <T
            keyName="owned_apps_install_count"
            defaultValue="Installed by {count, plural, one {# organization} other {# organizations}}"
            params={{ count: app.installCount }}
          />
        </span>
        <span aria-hidden="true">·</span>
        <AppInfoHint
          dataCy="organization-owned-apps-item-info"
          entries={[
            {
              label: (
                <T keyName="owned_app_field_app_id" defaultValue="App id" />
              ),
              value: app.appId,
            },
            {
              label: (
                <T keyName="owned_app_field_base_url" defaultValue="Base URL" />
              ),
              value: app.baseUrl,
            },
            {
              label: (
                <T
                  keyName="owned_app_field_manifest_url"
                  defaultValue="Manifest URL"
                />
              ),
              value: app.manifestUrl,
            },
          ]}
        />
      </StyledMetaLine>
      {getManifestHealth(app) === 'unhealthy' && (
        <StyledAttentionLine data-cy="organization-owned-apps-item-unhealthy">
          <StyledDot />
          <span>
            <T
              keyName="owned_apps_unhealthy_inline"
              defaultValue="Manifest checks are failing"
            />
          </span>
          <MuiLink
            component={Link}
            color="inherit"
            underline="always"
            fontWeight={600}
            sx={{
              '&&': {
                textDecoration: 'underline',
                textUnderlineOffset: 3,
              },
            }}
            to={detailLink}
            data-cy="organization-owned-apps-item-unhealthy-details"
          >
            <T
              keyName="owned_apps_unhealthy_details_link"
              defaultValue="Details"
            />
          </MuiLink>
        </StyledAttentionLine>
      )}
    </StyledItemMeta>

    <Button
      size="small"
      variant="outlined"
      component={Link}
      data-cy="organization-owned-apps-item-settings"
      to={detailLink}
    >
      <T keyName="owned_apps_manage_button" defaultValue="Manage" />
    </Button>
  </>
);
