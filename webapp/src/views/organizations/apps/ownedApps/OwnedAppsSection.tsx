import { useState } from 'react';
import { Box, Button, Typography, styled } from '@mui/material';
import { Plus } from '@untitled-ui/icons-react';
import { T } from '@tolgee/react';

import { useApiQuery } from 'tg.service/http/useQueryApi';
import { LINKS, PARAMS } from 'tg.constants/links';
import { AppsAlphaChip } from 'tg.component/apps/AppsAlphaBadge';
import { useOrganization } from 'tg.views/organizations/useOrganization';
import { OwnedAppListItem } from 'tg.views/organizations/apps/ownedApps/OwnedAppListItem';
import { OwnedAppRegisterDialog } from 'tg.views/organizations/apps/ownedApps/OwnedAppRegisterDialog';

type Props = {
  organizationId: number;
};

const StyledContainer = styled('div')`
  display: grid;
  border-radius: ${({ theme }) => theme.shape.borderRadius}px;
  border: 1px solid ${({ theme }) => theme.palette.divider};
  background: ${({ theme }) => theme.palette.background.paper};
`;

const StyledHeader = styled('div')`
  padding: ${({ theme }) => theme.spacing(2.5)};
`;

const StyledItem = styled('div')`
  display: flex;
  align-items: center;
  border-top: 1px solid ${({ theme }) => theme.palette.divider};
  padding: ${({ theme }) => theme.spacing(1.75, 2.5)};
  gap: ${({ theme }) => theme.spacing(1.75)};
`;

export const OwnedAppsSection = ({ organizationId }: Props) => {
  const organization = useOrganization();
  const [registerOpen, setRegisterOpen] = useState(false);

  const appsLoadable = useApiQuery({
    url: '/v2/organizations/{organizationId}/owned-apps',
    method: 'get',
    path: { organizationId },
  });

  const items = appsLoadable.data?._embedded?.ownedApps ?? [];

  const detailLink = (appId: number) =>
    organization
      ? LINKS.ORGANIZATION_APP.build({
          [PARAMS.ORGANIZATION_SLUG]: organization.slug,
          [PARAMS.APP_ID]: appId,
        })
      : '';

  return (
    <StyledContainer data-cy="organization-owned-apps-section">
      <StyledHeader>
        <Box display="flex" alignItems="flex-start" gap={2}>
          <Box flex={1} minWidth={0}>
            <Box display="flex" alignItems="center" gap={1}>
              <Typography variant="h6">
                <T
                  keyName="owned_apps_section_title"
                  defaultValue="Apps you registered"
                />
              </Typography>
              <AppsAlphaChip />
            </Box>
            <Typography variant="body2" color="text.secondary">
              <T
                keyName="owned_apps_section_description"
                defaultValue="Apps registered by organization {name}. You hold their app-level credentials and can take them off every organization that installed them."
                params={{ name: organization?.name ?? '' }}
              />
            </Typography>
          </Box>
          <Button
            variant="contained"
            color="primary"
            sx={{ flexShrink: 0, whiteSpace: 'nowrap' }}
            startIcon={<Plus width={19} height={19} />}
            data-cy="organization-owned-apps-register"
            onClick={() => setRegisterOpen(true)}
          >
            <T
              keyName="owned_apps_register_button"
              defaultValue="Register app"
            />
          </Button>
        </Box>
      </StyledHeader>

      {!appsLoadable.isLoading && !appsLoadable.error && items.length === 0 && (
        <StyledItem>
          <Typography
            variant="body2"
            color="text.secondary"
            data-cy="organization-owned-apps-empty"
          >
            <T
              keyName="owned_apps_empty"
              defaultValue="This organization has not registered any app yet. Register one from its manifest URL with the Register app button."
            />
          </Typography>
        </StyledItem>
      )}

      {items.map((app) => (
        <StyledItem
          key={app.id}
          data-cy="organization-owned-apps-item"
          data-cy-app-id={app.appId}
        >
          <OwnedAppListItem app={app} detailLink={detailLink(app.id)} />
        </StyledItem>
      ))}

      {registerOpen && (
        <OwnedAppRegisterDialog
          open={registerOpen}
          onClose={() => setRegisterOpen(false)}
        />
      )}
    </StyledContainer>
  );
};
