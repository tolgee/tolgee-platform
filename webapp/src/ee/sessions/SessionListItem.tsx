import { Box, Chip, styled } from '@mui/material';
import { T } from '@tolgee/react';

import { components } from 'tg.service/apiSchema.generated';
import { useApiMutation } from 'tg.service/http/useQueryApi';
import { useMessage } from 'tg.hooks/useSuccessMessage';
import { confirmation } from 'tg.hooks/confirmation';
import { FormatedDateTooltip } from 'tg.component/common/tooltip/FormatedDateTooltip';
import { getUserAgentDisplay } from 'tg.ee.module/sessions/getUserAgentDisplay';
import { SessionAuthTypeLabel } from 'tg.ee.module/sessions/SessionAuthTypeLabel';
import { SessionLocation } from 'tg.ee.module/sessions/SessionLocation';
import {
  SESSIONS_GRID_COLUMNS,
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
    'device action'
    'meta   meta';

  @container (min-width: ${WIDE_LAYOUT}) {
    grid-template-areas: 'device location created lastUsed action';
    grid-template-columns: ${SESSIONS_GRID_COLUMNS};
  }
`;

const StyledDevice = styled(Box)`
  grid-area: device;
  min-width: 0;
`;

const StyledDeviceName = styled(Box)`
  display: flex;
  align-items: center;
  gap: ${({ theme }) => theme.spacing(1)};
  font-weight: ${({ theme }) => theme.typography.fontWeightMedium};
  color: ${({ theme }) => theme.palette.text.primary};
`;

const StyledDeviceLabel = styled('span')`
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
`;

const StyledCaption = styled(Box)`
  font-size: ${({ theme }) => theme.typography.caption.fontSize};
  color: ${({ theme }) => theme.palette.text.secondary};
`;

type Props = {
  session: components['schemas']['UserSessionModel'];
};

export function SessionListItem({ session }: Props) {
  const message = useMessage();

  const revokeMutation = useApiMutation({
    url: '/v2/user/sessions/{id}',
    method: 'delete',
    invalidatePrefix: '/v2/user/sessions',
    options: {
      onSuccess: () => {
        message.success(
          <T keyName="session-revoked-message" defaultValue="Session revoked" />
        );
      },
    },
  });

  const onRevoke = () => {
    confirmation({
      confirmButtonText: (
        <T keyName="session-revoke-button" defaultValue="Revoke" />
      ),
      message: (
        <T
          keyName="session-revoke-confirmation-message"
          defaultValue="Do you really want to revoke this session? The device using it will be logged out."
        />
      ),
      onConfirm: () => revokeMutation.mutate({ path: { id: session.id } }),
    });
  };

  const device = session.userAgent
    ? getUserAgentDisplay(session.userAgent)
    : undefined;

  return (
    <StyledRoot data-cy="session-list-item" data-cy-session-ip={session.ip}>
      <StyledDevice>
        <StyledDeviceName
          data-cy="session-list-item-device"
          data-cy-device-known={device ? 'true' : 'false'}
          title={device?.title}
        >
          <StyledDeviceLabel>
            {device ? (
              device.label
            ) : (
              <T
                keyName="session-item-unknown-device"
                defaultValue="Unknown device"
              />
            )}
          </StyledDeviceLabel>
          {session.isCurrent && (
            <Chip
              data-cy="session-list-item-current-badge"
              size="small"
              color="primary"
              label={
                <T keyName="session-current-badge" defaultValue="This device" />
              }
            />
          )}
        </StyledDeviceName>
        <StyledCaption>
          <SessionAuthTypeLabel type={session.type} />
        </StyledCaption>
      </StyledDevice>

      <StyledRowMeta>
        <StyledRowCell sx={{ gridArea: 'location' }}>
          <StyledRowInlineLabel>
            <T keyName="sessions-column-location" defaultValue="Location" />
          </StyledRowInlineLabel>
          <SessionLocation session={session} />
        </StyledRowCell>

        <StyledRowCell
          sx={{ gridArea: 'created' }}
          data-cy="session-list-item-created"
        >
          <StyledRowInlineLabel>
            <T keyName="sessions-column-signed-in" defaultValue="Signed in" />
          </StyledRowInlineLabel>
          <FormatedDateTooltip date={session.createdAt} />
        </StyledRowCell>

        <StyledRowCell
          sx={{ gridArea: 'lastUsed' }}
          data-cy="session-list-item-last-used"
        >
          <StyledRowInlineLabel>
            <T keyName="sessions-column-last-used" defaultValue="Last used" />
          </StyledRowInlineLabel>
          {session.isCurrent ? (
            <T keyName="session-last-used-now" defaultValue="Active now" />
          ) : (
            <FormatedDateTooltip
              date={session.lastUsedAt ?? session.createdAt}
            />
          )}
        </StyledRowCell>
      </StyledRowMeta>

      <StyledRowAction>
        {!session.isCurrent && (
          <StyledRowRevokeButton
            data-cy="session-list-item-revoke-button"
            size="small"
            variant="text"
            onClick={onRevoke}
          >
            <T keyName="session-revoke-button" defaultValue="Revoke" />
          </StyledRowRevokeButton>
        )}
      </StyledRowAction>
    </StyledRoot>
  );
}
