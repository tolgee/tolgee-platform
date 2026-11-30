import { FunctionComponent, useRef, useState } from 'react';
import { T, useTranslate } from '@tolgee/react';
import { Alert, useMediaQuery, Link as MuiLink } from '@mui/material';
import { Link } from 'react-router-dom';
import { LINKS } from 'tg.constants/links';

import { DashboardPage } from 'tg.component/layout/DashboardPage';
import { TranslatedError } from 'tg.translationTools/TranslatedError';
import {
  CompactView,
  SPLIT_CONTENT_BREAK_POINT,
} from 'tg.component/layout/CompactView';
import { useReportOnce } from 'tg.hooks/useReportEvent';
import { useGlobalContext } from 'tg.globalContext/GlobalContext';

import { LoginCredentialsForm } from 'tg.component/security/Login/LoginCredentialsForm';
import { LoginSecondFactor } from 'tg.component/security/Login/LoginSecondFactor';
import { LoginMoreInfo } from 'tg.component/security/Login/LoginMoreInfo';
import { useRegistrationAllowed } from 'tg.globalContext/helpers';

export const LoginView: FunctionComponent<
  React.PropsWithChildren<unknown>
> = () => {
  const { t } = useTranslate();
  const credentialsRef = useRef({ username: '', password: '' });
  const [mfaMethods, setMfaMethods] = useState<string[]>();

  const error = useGlobalContext(
    (c) =>
      c.auth.loginLoadable.error ||
      c.auth.authorizeOAuthLoadable.error ||
      c.auth.redirectSsoUrlLoadable.error
  );
  const isLoading = useGlobalContext(
    (c) =>
      c.auth.loginLoadable.isLoading ||
      c.auth.authorizeOAuthLoadable.isLoading ||
      c.auth.redirectSsoUrlLoadable.isLoading
  );

  const isSmall = useMediaQuery(SPLIT_CONTENT_BREAK_POINT);

  const registrationAllowed = useRegistrationAllowed();

  useReportOnce('LOGIN_PAGE_OPENED');

  if (mfaMethods) {
    return (
      <LoginSecondFactor
        methods={mfaMethods}
        credentialsRef={credentialsRef}
        onMfaCancel={() => {
          setMfaMethods(undefined);
          credentialsRef.current!.password = '';
        }}
      />
    );
  }

  return (
    <DashboardPage>
      <CompactView
        maxWidth={isSmall ? 550 : 964}
        windowTitle={t('login_title')}
        title={t('login_title')}
        subtitle={
          registrationAllowed ? (
            <T
              keyName="login_subtitle"
              params={{
                link: <MuiLink to={LINKS.SIGN_UP.build()} component={Link} />,
              }}
            />
          ) : undefined
        }
        alerts={
          error?.code &&
          error.code !== 'mfa_enabled' &&
          !isLoading && (
            <Alert severity="error">
              <TranslatedError code={error.code} />
            </Alert>
          )
        }
        primaryContent={
          <LoginCredentialsForm
            credentialsRef={credentialsRef}
            onMfaEnabled={(methods) => setMfaMethods(methods)}
          />
        }
        secondaryContent={<LoginMoreInfo />}
      />
    </DashboardPage>
  );
};
