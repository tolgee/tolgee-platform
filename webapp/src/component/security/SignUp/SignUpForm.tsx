import React, { useState } from 'react';
import { Box, Link, styled, Typography } from '@mui/material';
import { LoadingButton } from '@mui/lab';
import { T, useTranslate } from '@tolgee/react';

import {
  LoadableType,
  StandardForm,
} from 'tg.component/common/form/StandardForm';
import { TextField } from 'tg.component/common/form/fields/TextField';
import { Validation } from 'tg.constants/GlobalValidationSchema';
import { useConfig } from 'tg.globalContext/helpers';
import { PasswordLabel } from '../SetPasswordField';
import { LabelHint } from 'tg.component/common/LabelHint';
import { useGlobalContext } from 'tg.globalContext/GlobalContext';
import { SignUpError } from './SignUpError';
import { PasswordVisibilityToggle } from 'tg.component/security/PasswordVisibilityToggle';

const StyledInputFields = styled('div')`
  display: grid;
  align-items: start;
  padding-bottom: 12px;
`;

const StyledSeparator = styled('div')`
  height: 32px;
  justify-self: center;
`;

const PasswordFieldWithValidation = React.lazy(
  () => import('tg.component/security/PasswordFieldWithValidation')
);

export type SignUpType = {
  name: string;
  email: string;
  password: string;
  organizationName: string;
  invitationCode?: string;
};

type Props = {
  onSubmit: (v) => void;
  loadable: LoadableType;
};

export const SignUpForm = (props: Props) => {
  const invitationCode = useGlobalContext((c) => c.auth.invitationCode);
  const invitationEmail = useGlobalContext((c) => c.auth.invitationEmail);
  const config = useConfig();
  const orgRequired = !invitationCode && config.userCanCreateOrganizations;

  const [showPassword, setShowPassword] = useState(false);

  const { t } = useTranslate();

  return (
    <>
      <StandardForm
        rootSx={{ mb: 1 }}
        saveActionLoadable={props.loadable}
        showResourceError={false}
        initialValues={
          {
            password: '',
            name: '',
            email: invitationEmail ?? '',
            organizationName: orgRequired ? '' : undefined,
          } as SignUpType
        }
        validationSchema={Validation.SIGN_UP(t, orgRequired)}
        submitButtons={
          <Box display="flex" flexDirection="column" alignItems="stretch">
            <LoadingButton
              data-cy="sign-up-submit-button"
              color="primary"
              type="submit"
              variant="contained"
              loading={props.loadable.isLoading}
            >
              <T keyName="sign_up_submit_button" />
            </LoadingButton>
          </Box>
        }
        onSubmit={props.onSubmit}
      >
        <StyledInputFields>
          <SignUpError loadable={props.loadable} />

          <TextField
            autoComplete="name"
            name="name"
            label={<T keyName="sign_up_form_full_name" />}
          />
          {orgRequired && (
            <TextField
              autoComplete="organization"
              name="organizationName"
              label={
                <LabelHint title={t('sign_up_form_organization_hint')}>
                  <T keyName="sign_up_form_organization_name" />
                </LabelHint>
              }
            />
          )}
          <StyledSeparator />

          <TextField
            name="email"
            label={<T keyName="sign_up_form_email" />}
            autoComplete="username email"
          />
          <PasswordFieldWithValidation
            label={<PasswordLabel />}
            inputProps={{ type: showPassword ? 'text' : 'password' }}
            autoComplete="password"
            InputProps={{
              endAdornment: (
                <PasswordVisibilityToggle
                  visible={showPassword}
                  onToggle={() => setShowPassword((v) => !v)}
                />
              ),
            }}
          />
          <Box mt={1}>
            <Typography variant="caption" fontSize={14}>
              <T
                keyName="sign-up-terms-and-conditions-message"
                params={{
                  Link: <Link href="https://tolgee.io/terms_and_conditions" />,
                }}
              />
            </Typography>
          </Box>
        </StyledInputFields>
      </StandardForm>
    </>
  );
};
