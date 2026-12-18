import { useMemo, useRef, useState } from 'react';
import { useQueryClient } from 'react-query';
import { T } from '@tolgee/react';
import { useHistory } from 'react-router-dom';
import { v4 as uuidv4 } from 'uuid';

import { securityService } from 'tg.service/SecurityService';
import { canReturnToAfterLogin } from 'tg.service/afterLoginLink';
import {
  ADMIN_JWT_LOCAL_STORAGE_KEY,
  tokenService,
} from 'tg.service/TokenService';
import { components } from 'tg.service/apiSchema.generated';
import { useApiMutation, useApiQuery } from 'tg.service/http/useQueryApi';
import { useInitialDataService } from './useInitialDataService';
import { LINKS, PARAMS } from 'tg.constants/links';
import { messageService } from 'tg.service/MessageService';
import { useLocalStorageState } from 'tg.hooks/useLocalStorageState';
import { PasskeyAssertion } from 'tg.component/security/passkeys/usePasskeyAssertion';

type LoginRequest = components['schemas']['LoginRequest'];
type JwtAuthenticationResponse =
  components['schemas']['JwtAuthenticationResponse'];
type SignUpDto = components['schemas']['SignUpDto'];
type SuperTokenAction = {
  onCancel: () => void;
  /**
   * Resolves to true when the operation retried with the super token went through.
   */
  onSuccess: () => Promise<boolean>;
};

export type PasskeyPromptTrigger = 'SIGN_IN' | 'STEP_UP';
export type PasskeyPromptEvent = {
  trigger: PasskeyPromptTrigger;
  userId: number | undefined;
  invitationAccepted?: boolean;
  recoveryCodeUsed?: boolean;
};

const TOTP_CODE = /^\d{6}$/;

export const isRecoveryCode = (otp: string | undefined) =>
  !!otp && !TOTP_CODE.test(otp);

export const INVITATION_CODE_STORAGE_KEY = 'invitationCode';
export const INVITATION_EMAIL_STORAGE_KEY = 'invitationEmail';

export const PUBLIC_AUTH_FETCH_OPTIONS = {
  disableAuthRedirect: true,
  disableErrorNotification: true,
  disable404Redirect: true,
  disableAutoErrorHandle: true,
} as const;

const LOCAL_STORAGE_OAUTH_STATE_KEY = 'oauth2State';
const LOCAL_STORAGE_SSO_STATE_KEY = 'ssoState';
const LOCAL_STORAGE_DOMAIN_KEY = 'ssoDomain';

export function getRedirectUrl(userId?: number) {
  const link = securityService.getAfterLoginLink();
  if (link?.url && (link.userId === undefined || link.userId === userId)) {
    // apply afterLogin redirect (check if the user is same as last time)
    return link.url;
  } else {
    return LINKS.AFTER_LOGIN.build();
  }
}

const LOGOUT_REVOKE_TIMEOUT_MS = 3000;

export const useAuthService = (
  initialData: ReturnType<typeof useInitialDataService>
) => {
  const loginLoadable = useApiMutation({
    url: '/api/public/generatetoken',
    method: 'post',
    fetchOptions: PUBLIC_AUTH_FETCH_OPTIONS,
  });

  const passkeyLoginLoadable = useApiMutation({
    url: '/api/public/passkey/login',
    method: 'post',
    fetchOptions: PUBLIC_AUTH_FETCH_OPTIONS,
  });

  const authorizeOAuthLoadable = useApiMutation({
    url: '/api/public/authorize_oauth/{serviceType}',
    method: 'get',
    fetchOptions: PUBLIC_AUTH_FETCH_OPTIONS,
  });

  const redirectSsoUrlLoadable = useApiMutation({
    url: '/api/public/authorize_oauth/sso/authentication-url',
    method: 'post',
    fetchOptions: PUBLIC_AUTH_FETCH_OPTIONS,
  });

  const revokeCurrentSessionLoadable = useApiMutation({
    url: '/v2/user/sessions/current',
    method: 'delete',
    fetchOptions: {
      disableAuthRedirect: true,
      disableErrorNotification: true,
      disable404Redirect: true,
      disableAutoErrorHandle: true,
    },
    options: {
      noGlobalLoading: true,
    },
  });

  const acceptInvitationLoadable = useApiMutation({
    url: '/v2/invitations/{code}/accept',
    method: 'put',
  });

  const signupLoadable = useApiMutation({
    url: `/api/public/sign_up`,
    method: 'post',
    fetchOptions: {
      disableAutoErrorHandle: true,
      disableErrorNotification: true,
      disable404Redirect: true,
    },
  });

  const queryClient = useQueryClient();

  const [jwtToken, _setJwtToken] = useState<string | undefined>(
    tokenService.getToken()
  );

  const [adminToken, setAdminToken] = useLocalStorageState({
    initial: undefined,
    key: ADMIN_JWT_LOCAL_STORAGE_KEY,
  });

  const [superTokenAfter, setSuperTokenAfter] = useState<SuperTokenAction[]>(
    []
  );
  const [userId, setUserId] = useState<number>();
  const signInAttemptRef = useRef(0);
  const appliedSignInAttemptRef = useRef(0);
  const [passkeyPromptEvent, setPasskeyPromptEvent] =
    useState<PasskeyPromptEvent>();
  const [invitationCode, _setInvitationCode, getInvitationCode] =
    useLocalStorageState({
      initial: undefined,
      key: INVITATION_CODE_STORAGE_KEY,
    });
  const [invitationEmail, _setInvitationEmail] = useLocalStorageState({
    initial: undefined,
    key: INVITATION_EMAIL_STORAGE_KEY,
  });

  const [allowRegistration, setAllowRegistration] = useState(
    Boolean(invitationCode)
  );

  function setInvitationCode(code: string | undefined, email?: string) {
    _setInvitationCode(code);
    _setInvitationEmail(code ? email : undefined);
    if (code) {
      setAllowRegistration(true);
    }
  }

  const history = useHistory();

  async function getSsoAuthLinkByDomain(domain: string) {
    localStorage.setItem(LOCAL_STORAGE_DOMAIN_KEY, domain);
    const state = generateSsoStateKey();
    return await redirectSsoUrlLoadable.mutateAsync({
      content: { 'application/json': { domain, state } },
    });
  }

  function useSsoAuthLinkByDomain(domain: string) {
    const state = useMemo(() => generateSsoStateKey(), []);
    localStorage.setItem(LOCAL_STORAGE_DOMAIN_KEY, domain);
    return useApiQuery({
      url: '/api/public/authorize_oauth/sso/authentication-url',
      method: 'post',
      content: { 'application/json': { domain, state } },
      fetchOptions: {
        disableAutoErrorHandle: true,
        disableErrorNotification: true,
        disable404Redirect: true,
      },
    });
  }

  function getLastSsoDomain() {
    return localStorage.getItem(LOCAL_STORAGE_DOMAIN_KEY) ?? undefined;
  }

  function generateStateKey(key: string): string {
    const state = uuidv4();
    localStorage.setItem(key, state);
    return state;
  }

  function generateOAuthStateKey(): string {
    return generateStateKey(LOCAL_STORAGE_OAUTH_STATE_KEY);
  }

  function getOAuthStateKey(): string | undefined {
    return localStorage.getItem(LOCAL_STORAGE_OAUTH_STATE_KEY) ?? undefined;
  }

  function clearOAuthStateKey() {
    localStorage.removeItem(LOCAL_STORAGE_OAUTH_STATE_KEY);
  }

  function generateSsoStateKey(): string {
    return generateStateKey(LOCAL_STORAGE_SSO_STATE_KEY);
  }

  function getSsoStateKey(): string | undefined {
    return localStorage.getItem(LOCAL_STORAGE_SSO_STATE_KEY) ?? undefined;
  }

  function clearSsoStateKey() {
    localStorage.removeItem(LOCAL_STORAGE_SSO_STATE_KEY);
  }

  async function setJwtToken(token: string | undefined) {
    // Elevating to a super token keeps the same user.
    const userChanged =
      tokenService.getUserId(token) !== tokenService.getUserId(jwtToken);
    if (userChanged) {
      queryClient.clear();
    }
    _setJwtToken(token);
    if (token) {
      tokenService.setToken(token);
    } else {
      tokenService.disposeToken();
    }
    if (userChanged) {
      return initialData.actions.invalidateInitialData();
    } else {
      return initialData.actions.refetchInitialData();
    }
  }

  async function handleAcceptInvitation() {
    // use code directly from localstorage
    // react state might be outdated, but we don't want to wait for next render
    const code = getInvitationCode();
    if (code) {
      try {
        await acceptInvitationLoadable.mutateAsync({
          path: { code },
        });
      } catch (error: any) {
        // we want to continue regardless, error will be logged
      }

      setInvitationCode(undefined);
    }
  }

  async function handleAfterLogin(
    { accessToken }: JwtAuthenticationResponse,
    isSuperseded = () => false
  ) {
    // don't re-render the page yet
    tokenService.setToken(accessToken!);
    await handleAcceptInvitation();
    if (isSuperseded()) return false;
    // now set the JWT, when we are already redirecting
    setUserId(tokenService.getUserId(accessToken));
    setJwtToken(accessToken!);
    return true;
  }

  async function revokeCurrentSession(alsoRevokeToken?: string) {
    const revokes: Promise<unknown>[] = [];
    if (tokenService.getToken()) {
      revokes.push(revokeCurrentSessionLoadable.mutateAsync({}));
    }
    if (alsoRevokeToken) {
      // the HTTP services always send the current (impersonation) token, so the admin's goes by hand
      revokes.push(
        fetch(`${import.meta.env.VITE_APP_API_URL}/v2/user/sessions/current`, {
          method: 'DELETE',
          headers: { Authorization: `Bearer ${alsoRevokeToken}` },
        })
      );
    }
    // a hung revoke must never block dropping or swapping the local token: the timeout wins the race
    await Promise.race([
      Promise.allSettled(revokes),
      new Promise((resolve) => setTimeout(resolve, LOGOUT_REVOKE_TIMEOUT_MS)),
    ]);
  }

  function redirectToAfterLoginLink(forUserId: number | undefined) {
    history.replace(getRedirectUrl(forUserId));
    securityService.removeAfterLoginLink();
  }

  const state = {
    allowPrivate: Boolean(
      jwtToken || !initialData.state?.serverConfiguration.authentication
    ),
    jwtToken,
    adminToken,
    superTokenNeeded: superTokenAfter.length > 0,
    loginLoadable,
    passkeyLoginLoadable,
    signupLoadable,
    authorizeOAuthLoadable,
    redirectSsoUrlLoadable,
    allowRegistration,
    invitationCode,
    invitationEmail,
    passkeyPromptEvent,
  };

  async function loginRedirectSso(domain: string) {
    const response = await getSsoAuthLinkByDomain(domain);
    window.location.href = response.redirectUrl;
  }

  const actions = {
    async login(credentials: LoginRequest) {
      const attempt = ++signInAttemptRef.current;
      const response = await loginLoadable.mutateAsync(
        {
          content: { 'application/json': credentials },
        },
        {
          onError: (error) => {
            if (error.code === 'third_party_switch_initiated') {
              history.replace(LINKS.ACCEPT_AUTH_PROVIDER_CHANGE.build());
            }
            if (error.code === 'use_sso_for_authentication_instead') {
              loginRedirectSso(error.params?.[0]);
            }
          },
        }
      );
      if (attempt < appliedSignInAttemptRef.current) return;
      appliedSignInAttemptRef.current = attempt;
      const invitationAccepted = Boolean(getInvitationCode());
      const applied = await handleAfterLogin(
        response!,
        () => attempt < appliedSignInAttemptRef.current
      );
      if (!applied) return;
      setPasskeyPromptEvent({
        trigger: 'SIGN_IN',
        userId: tokenService.getUserId(response!.accessToken),
        invitationAccepted,
        recoveryCodeUsed: isRecoveryCode(credentials.otp),
      });
    },
    async loginWithPasskey(request: PasskeyAssertion) {
      const attempt = ++signInAttemptRef.current;
      const response = await passkeyLoginLoadable.mutateAsync(
        {
          content: { 'application/json': request },
        },
        {
          onError: (error) => {
            if (error.code === 'use_sso_for_authentication_instead') {
              loginRedirectSso(error.params?.[0]);
            }
          },
        }
      );
      if (attempt < appliedSignInAttemptRef.current) return;
      appliedSignInAttemptRef.current = attempt;
      await handleAfterLogin(
        response!,
        () => attempt < appliedSignInAttemptRef.current
      );
    },
    async loginWithOAuthCode(type: string, code: string, domain?: string) {
      const redirectUri = LINKS.OAUTH_RESPONSE.buildWithOrigin({
        [PARAMS.SERVICE_TYPE]: type,
      });
      const response = await authorizeOAuthLoadable.mutateAsync(
        {
          path: { serviceType: type },
          query: {
            code,
            redirect_uri: redirectUri,
            invitationCode: getInvitationCode(),
            domain,
          },
        },
        {
          onError: (error) => {
            if (error.code === 'third_party_switch_initiated') {
              history.replace(LINKS.ACCEPT_AUTH_PROVIDER_CHANGE.build());
            }
            if (error.code === 'invitation_code_does_not_exist_or_expired') {
              setInvitationCode(undefined);
            }
            if (error.code === 'use_sso_for_authentication_instead') {
              loginRedirectSso(error.params?.[0]);
            }
          },
        }
      );
      setInvitationCode(undefined);
      await handleAfterLogin(response!);
      redirectToAfterLoginLink(tokenService.getUserId(response!.accessToken));
    },
    loginRedirectSso,
    getSsoAuthLinkByDomain,
    useSsoAuthLinkByDomain,
    generateSsoStateKey,
    getSsoStateKey,
    clearSsoStateKey,
    generateOAuthStateKey,
    getOAuthStateKey,
    clearOAuthStateKey,
    getLastSsoDomain,
    async signUp(data: Omit<SignUpDto, 'invitationCode'>) {
      signupLoadable.mutate(
        {
          content: {
            'application/json': {
              ...data,
              invitationCode: getInvitationCode(),
            },
          },
        },
        {
          onError: (error) => {
            if (error.code === 'invitation_code_does_not_exist_or_expired') {
              setInvitationCode(undefined);
            } else {
              error.handleError?.();
            }
          },
          onSuccess(data) {
            setInvitationCode(undefined);
            handleAfterLogin(data);
            messageService.success(<T keyName="sign_up_success_message" />);
          },
        }
      );
    },
    handleAfterLogin,
    redirectAfterLogin() {
      redirectToAfterLoginLink(userId);
    },
    returnHereAfterLogin(
      location = history.location.pathname + history.location.search
    ) {
      if (canReturnToAfterLogin(location)) {
        securityService.saveAfterLoginLink({ url: location, userId });
      }
    },
    async logout() {
      await revokeCurrentSession(adminToken);
      setPasskeyPromptEvent(undefined);
      setAdminToken(undefined);
      return setJwtToken(undefined);
    },
    waitForSuperToken(afterAction: SuperTokenAction) {
      setSuperTokenAfter((value) => {
        const existing = value || [];
        return [...existing, afterAction];
      });
    },
    superTokenRequestCancel() {
      superTokenAfter?.forEach(({ onCancel }) => onCancel());
      setSuperTokenAfter([]);
    },
    async superTokenRequestSuccess(
      token: string,
      { confirmedWithoutPasskey = false, recoveryCodeUsed = false } = {}
    ) {
      setJwtToken(token);
      const retried = superTokenAfter.map(({ onSuccess }) => onSuccess());
      setSuperTokenAfter([]);
      if (!confirmedWithoutPasskey) {
        return;
      }
      const wentThrough = await Promise.all(retried);
      if (wentThrough.length > 0 && wentThrough.every(Boolean)) {
        setPasskeyPromptEvent({
          trigger: 'STEP_UP',
          userId: tokenService.getUserId(token),
          recoveryCodeUsed,
        });
      }
    },
    consumePasskeyPromptEvent() {
      setPasskeyPromptEvent(undefined);
    },
    debugCustomerAccount(customerJwt: string) {
      setAdminToken(jwtToken);
      setJwtToken(customerJwt);
    },
    async exitDebugCustomerAccount() {
      if (adminToken === undefined) {
        return;
      }
      await revokeCurrentSession();
      setAdminToken(undefined);
      setJwtToken(adminToken);
    },
    exitDebugCustomerAccountOrLogout() {
      const storedAdminToken = tokenService.getAdminToken() ?? undefined;
      setAdminToken(undefined);
      setJwtToken(storedAdminToken);
    },
    setInvitationCode,
    currentLocation() {
      return history.location.pathname + history.location.search;
    },
    redirectTo(url: string) {
      history.replace(url);
    },
  };

  return { state, actions };
};
