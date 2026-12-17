import { Box, styled } from '@mui/material';
import { T } from '@tolgee/react';

import { components } from 'tg.service/apiSchema.generated';
import { useApiMutation } from 'tg.service/http/useQueryApi';
import { useMessage } from 'tg.hooks/useSuccessMessage';
import { confirmation } from 'tg.hooks/confirmation';
import { FormatedDateTooltip } from 'tg.component/common/tooltip/FormatedDateTooltip';
import {
  CONNECTED_APPS_GRID_COLUMNS,
  StyledRow,
  StyledRowAction,
  StyledRowCell,
  StyledRowInlineLabel,
  StyledRowMeta,
  StyledRowRevokeButton,
  WIDE_LAYOUT,
} from 'tg.ee.module/accountSecurity/accountListRow';

const StyledRoot = styled(StyledRow)`
  grid-template-areas:
    'app  action'
    'meta meta';

  @container (min-width: ${WIDE_LAYOUT}) {
    grid-template-areas: 'app access projects authorized lastActive action';
    grid-template-columns: ${CONNECTED_APPS_GRID_COLUMNS};
  }
`;

const StyledApp = styled(Box)`
  grid-area: app;
  min-width: 0;
  font-weight: ${({ theme }) => theme.typography.fontWeightMedium};
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: ${({ theme }) => theme.palette.text.primary};
`;

type Props = {
  app: components['schemas']['ConnectedAppModel'];
};

export function ConnectedAppItem({ app }: Props) {
  const message = useMessage();

  const revokeMutation = useApiMutation({
    url: '/v2/user/connected-apps/{id}',
    method: 'delete',
    invalidatePrefix: '/v2/user/connected-apps',
    options: {
      onSuccess: () => {
        message.success(
          <T
            keyName="connected-app-revoked-message"
            defaultValue="App disconnected"
          />
        );
      },
    },
  });

  const onRevoke = () => {
    confirmation({
      confirmButtonText: (
        <T keyName="connected-app-revoke-button" defaultValue="Disconnect" />
      ),
      message: (
        <T
          keyName="connected-app-revoke-confirmation-message"
          defaultValue="Do you really want to disconnect this app? It will lose access to your account until you authorize it again."
        />
      ),
      onConfirm: () => revokeMutation.mutate({ path: { id: app.id } }),
    });
  };

  return (
    <StyledRoot
      data-cy="connected-app-list-item"
      data-cy-client-id={app.clientId}
    >
      <StyledApp>{app.clientName}</StyledApp>

      <StyledRowMeta>
        <StyledRowCell sx={{ gridArea: 'access' }}>
          <StyledRowInlineLabel>
            <T keyName="connected-apps-column-access" defaultValue="Access" />
          </StyledRowInlineLabel>
          {app.scopes.join(', ')}
        </StyledRowCell>

        <StyledRowCell
          sx={{ gridArea: 'projects' }}
          data-cy="connected-app-projects"
        >
          <StyledRowInlineLabel>
            <T
              keyName="connected-apps-column-projects"
              defaultValue="Projects"
            />
          </StyledRowInlineLabel>
          {app.allProjects ? (
            <T
              keyName="connected-app-all-projects"
              defaultValue="All projects"
            />
          ) : (
            app.projects.map((project) => project.name).join(', ')
          )}
        </StyledRowCell>

        <StyledRowCell sx={{ gridArea: 'authorized' }}>
          <StyledRowInlineLabel>
            <T
              keyName="connected-apps-column-authorized"
              defaultValue="Authorized"
            />
          </StyledRowInlineLabel>
          <FormatedDateTooltip date={app.authorizedAt} />
        </StyledRowCell>

        <StyledRowCell sx={{ gridArea: 'lastActive' }}>
          <StyledRowInlineLabel>
            <T
              keyName="connected-apps-column-last-active"
              defaultValue="Last active"
            />
          </StyledRowInlineLabel>
          {app.lastActiveAt ? (
            <FormatedDateTooltip date={app.lastActiveAt} />
          ) : (
            '-'
          )}
        </StyledRowCell>
      </StyledRowMeta>

      <StyledRowAction>
        <StyledRowRevokeButton
          data-cy="connected-app-revoke-button"
          size="small"
          disabled={revokeMutation.isLoading}
          onClick={onRevoke}
        >
          <T keyName="connected-app-revoke-button" defaultValue="Disconnect" />
        </StyledRowRevokeButton>
      </StyledRowAction>
    </StyledRoot>
  );
}
