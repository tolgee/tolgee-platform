import React from 'react';
import { T, useTranslate } from '@tolgee/react';
import { useFormikContext } from 'formik';
import { TextField } from 'tg.component/common/form/fields/TextField';

type Props = {
  disabled: boolean;
  keepsStoredSecret: (tokenUri: string | undefined) => boolean;
};

export const SsoClientSecretField = ({
  disabled,
  keepsStoredSecret,
}: Props) => {
  const { t } = useTranslate();
  const { values } = useFormikContext<{ tokenUri?: string }>();
  return (
    <TextField
      disabled={disabled}
      variant="standard"
      name="clientSecret"
      label={<T keyName="organization_sso_client_secret" />}
      minHeight={false}
      helperText={<T keyName="sso_client_secret_helper_text" />}
      {...(keepsStoredSecret(values.tokenUri) && {
        placeholder: `<${t('storage_form_keep_as_is')}>`,
        InputLabelProps: { shrink: true },
      })}
    />
  );
};
