import { Box, Chip, IconButton, styled, Tooltip } from '@mui/material';
import { Edit02, Key01, Trash01 } from '@untitled-ui/icons-react';
import { T, useTranslate } from '@tolgee/react';

import { components } from 'tg.service/apiSchema.generated';
import { useApiMutation } from 'tg.service/http/useQueryApi';
import { useDateFormatter } from 'tg.hooks/useLocale';
import { confirmation } from 'tg.hooks/confirmation';
import { messageService } from 'tg.service/MessageService';

type PasskeyModel = components['schemas']['PasskeyModel'];

const StyledRenameButton = styled(IconButton)`
  opacity: 0;
  transition: opacity 0.1s;
  @media (hover: none) {
    opacity: 1;
  }
`;

const StyledItem = styled('div')`
  display: flex;
  align-items: center;
  gap: ${({ theme }) => theme.spacing(2)};
  padding: ${({ theme }) => theme.spacing(1.5, 2)};
  & + & {
    border-top: 1px solid ${({ theme }) => theme.palette.divider};
  }
  &:hover .passkey-rename,
  &:focus-within .passkey-rename {
    opacity: 1;
  }
`;

const StyledIcon = styled(Key01)`
  color: ${({ theme }) => theme.palette.text.secondary};
  flex-shrink: 0;
`;

const StyledDetails = styled('div')`
  font-size: ${({ theme }) => theme.typography.pxToRem(14)};
  color: ${({ theme }) => theme.palette.text.secondary};
`;

type Props = {
  passkey: PasskeyModel;
  onRename?: () => void;
  onDeleted: () => void;
};

export const PasskeyItem = ({ passkey, onRename, onDeleted }: Props) => {
  const { t } = useTranslate();
  const formatDate = useDateFormatter();

  const deleteLoadable = useApiMutation({
    url: '/v2/user/passkeys/{id}',
    method: 'delete',
    invalidatePrefix: '/v2/user/passkeys',
  });

  const added = passkey.createdAt
    ? formatDate(passkey.createdAt, { dateStyle: 'medium' })
    : '';
  const lastUsed = passkey.lastUsedAt
    ? formatDate(passkey.lastUsedAt, { dateStyle: 'medium' })
    : undefined;

  function handleDelete() {
    confirmation({
      title: (
        <T
          keyName="passkey-delete-title"
          defaultValue="Delete passkey “<passkeyName>{name}</passkeyName>”?"
          params={{
            name: passkey.name,
            passkeyName: (
              <span data-cy="passkey-delete-name" data-cy-name={passkey.name} />
            ),
          }}
        />
      ),
      message: (
        <T
          keyName="passkey-delete-message"
          defaultValue="You will no longer be able to sign in or confirm sensitive actions with “{name}”."
          params={{ name: passkey.name }}
        />
      ),
      confirmButtonText: <T keyName="global_delete_button" />,
      onConfirm() {
        deleteLoadable
          .mutateAsync({ path: { id: passkey.id } })
          .then(onDeleted)
          .then(() =>
            messageService.success(
              <T
                keyName="passkey-deleted-success"
                defaultValue="Passkey deleted"
              />
            )
          )
          .catch(() => {});
      },
    });
  }

  return (
    <StyledItem data-cy="passkey-item" data-cy-name={passkey.name}>
      <StyledIcon width={24} height={24} />
      <Box flexGrow={1} minWidth={0}>
        <Box display="flex" alignItems="center" gap={0.5}>
          <Box
            data-cy="passkey-item-name"
            fontWeight={500}
            overflow="hidden"
            textOverflow="ellipsis"
            whiteSpace="nowrap"
          >
            {passkey.name}
          </Box>
          {onRename && (
            <Tooltip title={t('passkey-rename-title', 'Rename passkey')}>
              <StyledRenameButton
                className="passkey-rename"
                size="small"
                onClick={onRename}
                data-cy="passkey-item-rename"
                aria-label={t('passkey-rename-title', 'Rename passkey')}
              >
                <Edit02 width={16} height={16} />
              </StyledRenameButton>
            </Tooltip>
          )}
        </Box>
        <StyledDetails data-cy="passkey-item-details">
          {lastUsed ? (
            <T
              keyName="passkey-item-added-and-used"
              defaultValue="Added {added}, last used {lastUsed}"
              params={{ added, lastUsed }}
            />
          ) : (
            <T
              keyName="passkey-item-added-never-used"
              defaultValue="Added {added}, not used yet"
              params={{ added }}
            />
          )}
        </StyledDetails>
      </Box>
      {passkey.backedUp && (
        <Tooltip
          title={t(
            'passkey-synced-hint',
            'This passkey is synced across your devices by your password manager or platform account.'
          )}
        >
          <Chip
            size="small"
            data-cy="passkey-item-synced"
            label={t('passkey-synced-label', 'Synced')}
          />
        </Tooltip>
      )}
      <Tooltip title={t('passkey-delete-tooltip', 'Delete passkey')}>
        <IconButton
          size="small"
          onClick={handleDelete}
          data-cy="passkey-item-delete"
          aria-label={t('passkey-delete-tooltip', 'Delete passkey')}
        >
          <Trash01 width={20} height={20} />
        </IconButton>
      </Tooltip>
    </StyledItem>
  );
};
