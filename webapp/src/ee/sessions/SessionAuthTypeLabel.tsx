import { ReactElement } from 'react';
import { T } from '@tolgee/react';
import { components } from 'tg.service/apiSchema.generated';

type UserSessionModel = components['schemas']['UserSessionModel'];
type UserSessionType = UserSessionModel['type'];

const LABELS: Record<UserSessionType, ReactElement> = {
  LOGIN_NATIVE: <T keyName="session-auth-type-login_native" />,
  LOGIN_GITHUB: <T keyName="session-auth-type-login_github" />,
  LOGIN_GOOGLE: <T keyName="session-auth-type-login_google" />,
  LOGIN_OAUTH2: <T keyName="session-auth-type-login_oauth2" />,
  LOGIN_SSO: <T keyName="session-auth-type-login_sso" />,
  LOGIN_PASSKEY: <T keyName="session-auth-type-login_passkey" />,
  SIGN_UP: <T keyName="session-auth-type-sign_up" />,
  EMAIL_VERIFICATION: <T keyName="session-auth-type-email_verification" />,
  IMPERSONATION: <T keyName="session-auth-type-impersonation" />,
  TEST: <T keyName="session-auth-type-test" />,
  UNKNOWN: <T keyName="session-auth-type-unknown" />,
};

export function SessionAuthTypeLabel({ type }: { type: UserSessionType }) {
  return LABELS[type] ?? LABELS.UNKNOWN;
}
