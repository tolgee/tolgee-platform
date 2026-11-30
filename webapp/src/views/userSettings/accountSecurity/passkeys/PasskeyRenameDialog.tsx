import { Dialog, DialogContent, DialogTitle, Typography } from '@mui/material';
import { T, useTranslate } from '@tolgee/react';

import { components } from 'tg.service/apiSchema.generated';
import { useApiMutation } from 'tg.service/http/useQueryApi';
import { StandardForm } from 'tg.component/common/form/StandardForm';
import { TextField } from 'tg.component/common/form/fields/TextField';
import { Validation } from 'tg.constants/GlobalValidationSchema';

type PasskeyModel = components['schemas']['PasskeyModel'];

type Props = {
  passkey: PasskeyModel;
  isNew?: boolean;
  onClose: () => void;
};

export const PasskeyRenameDialog = ({ passkey, isNew, onClose }: Props) => {
  const { t } = useTranslate();

  const renameLoadable = useApiMutation({
    url: '/v2/user/passkeys/{id}',
    method: 'put',
    invalidatePrefix: '/v2/user/passkeys',
  });

  return (
    <Dialog
      open={true}
      onClose={onClose}
      fullWidth
      maxWidth="xs"
      data-cy="passkey-rename-dialog"
    >
      <DialogTitle>
        {isNew ? (
          <T
            keyName="passkey-name-new-title"
            defaultValue="Name your passkey"
          />
        ) : (
          <T keyName="passkey-rename-title" defaultValue="Rename passkey" />
        )}
      </DialogTitle>
      <DialogContent>
        {isNew && (
          <Typography variant="body2" mb={2}>
            <T
              keyName="passkey-name-new-hint"
              defaultValue="Pick a name that helps you recognize where this passkey is stored, for example your laptop or password manager."
            />
          </Typography>
        )}
        <StandardForm
          initialValues={{ name: passkey.name }}
          validationSchema={Validation.PASSKEY_RENAME}
          saveActionLoadable={renameLoadable}
          onCancel={onClose}
          onSubmit={(values) =>
            renameLoadable.mutate(
              {
                path: { id: passkey.id },
                content: { 'application/json': { name: values.name.trim() } },
              },
              { onSuccess: onClose }
            )
          }
        >
          <TextField
            name="name"
            autoFocus
            label={t('passkey-rename-name-label', 'Name')}
            inputProps={{
              'data-cy': 'passkey-rename-input',
              maxLength: 100,
            }}
          />
        </StandardForm>
      </DialogContent>
    </Dialog>
  );
};
