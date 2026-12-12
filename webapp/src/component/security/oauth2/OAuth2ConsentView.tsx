import React, { useEffect, useRef, useState } from 'react';
import { T, useTranslate } from '@tolgee/react';
import { Alert, Box, styled } from '@mui/material';

import { DashboardPage } from 'tg.component/layout/DashboardPage';
import { CompactView } from 'tg.component/layout/CompactView';
import { FullPageLoading } from 'tg.component/common/FullPageLoading';
import LoadingButton from 'tg.component/common/form/LoadingButton';
import { useApiMutation, useApiQuery } from 'tg.service/http/useQueryApi';
import { usePreferredOrganization } from 'tg.globalContext/helpers';
import { isRequestedProjectInaccessible } from 'tg.component/security/oauth2/consentProjectAccess';
import {
  authorizeRequestFromSearch,
  consentRequest,
} from 'tg.component/security/oauth2/oauth2ConsentSubmit';
import {
  PROJECT_CREATION_SCOPE,
  chosenOrganizationOf,
  isChoiceComplete,
} from 'tg.component/security/oauth2/consentProjectChoice';
import { useConsentChoices } from 'tg.component/security/oauth2/useConsentChoices';
import {
  consentOrganizationNotes,
  consentProjectPickerLabels,
} from 'tg.component/security/oauth2/consentChoiceTexts';
import { ConsentProjectPicker } from 'tg.component/security/oauth2/ConsentProjectPicker';
import { ConsentOrganizationPicker } from 'tg.component/security/oauth2/ConsentOrganizationPicker';
import { ConsentPermissions } from 'tg.component/security/oauth2/ConsentPermissions';
import { ConsentOrganizationPermissions } from 'tg.component/security/oauth2/ConsentOrganizationPermissions';
import { ConsentAppNotice } from 'tg.component/security/oauth2/ConsentAppNotice';

const StyledButtons = styled(Box)`
  display: flex;
  gap: ${({ theme }) => theme.spacing(2)};
  justify-content: flex-end;
  margin-top: ${({ theme }) => theme.spacing(3)};
`;

const OAuth2ConsentView: React.FC<React.PropsWithChildren<unknown>> = () => {
  const { t } = useTranslate();
  const [state, setState] = useState<string>();
  const { preferredOrganization } = usePreferredOrganization();
  const openedRef = useRef(false);
  const [failed, setFailed] = useState(false);
  const [submitting, setSubmitting] = useState(false);

  const authorize = useApiMutation({
    url: '/v2/oauth2/authorize',
    method: 'post',
    options: {
      onSuccess(result) {
        if (result.redirectUrl) {
          window.location.replace(result.redirectUrl);
          return;
        }
        if (!result.consentState) {
          setFailed(true);
          return;
        }
        setState(result.consentState);
      },
      onError: () => setFailed(true),
    },
  });
  const consent = useApiMutation({
    url: '/v2/oauth2/consent',
    method: 'post',
  });

  useEffect(() => {
    // StrictMode double-invokes the effect on the same fiber; without this the second call opens a grant nobody
    // ever sees. A genuine remount gets a fresh ref and deliberately starts a new authorization.
    if (openedRef.current) {
      return;
    }
    openedRef.current = true;
    authorize.mutate({
      content: {
        'application/json': authorizeRequestFromSearch(window.location.search),
      },
    });
  }, []);

  const consentLoadable = useApiQuery({
    url: '/v2/oauth2/consent-info',
    method: 'get',
    query: { state: state! },
    options: { enabled: Boolean(state) },
  });
  const info = consentLoadable.data;
  const requestsOrganizationScopes = Boolean(info?.organizationScopes.length);

  const organizationsLoadable = useApiQuery({
    url: '/v2/organizations',
    method: 'get',
    query: { size: 1 },
    options: { enabled: requestsOrganizationScopes },
  });

  const firstOrganization =
    organizationsLoadable.data?._embedded?.organizations?.[0];
  const defaultOrganization = preferredOrganization ?? firstOrganization;
  const hasOneOrganization =
    organizationsLoadable.data?.page?.totalElements === 1;
  const organizationsReady =
    !requestsOrganizationScopes || Boolean(organizationsLoadable.data);

  const {
    projectScopes,
    selectedScopes,
    setSelectedScopes,
    selectedOrganizationScopes,
    setSelectedOrganizationScopes,
    projectChoice,
    setProjectChoice,
    organizationChoice,
    changeOrganization,
    grantableOrganizationScopes,
    roleHoldsNoRequestedOrganizationScope,
    approvedScopes,
  } = useConsentChoices(
    info,
    organizationsReady,
    hasOneOrganization ? firstOrganization : undefined
  );

  const submitDecision = (scopes: string[]) => {
    setSubmitting(true);
    consent.mutate(
      {
        content: {
          'application/json': consentRequest({
            state: state!,
            approvedScopes: scopes,
            projectChoice,
            organizationChoice,
          }),
        },
      },
      {
        onSuccess: (result) => window.location.replace(result.redirectUrl),
        onError: () => {
          setSubmitting(false);
          setFailed(true);
        },
      }
    );
  };

  const deny = () => submitDecision([]);
  const allow = () => submitDecision(approvedScopes);

  if (failed || consentLoadable.isError || organizationsLoadable.isError) {
    return (
      <DashboardPage hideQuickStart>
        <CompactView
          windowTitle={t('oauth2_consent_title', 'Authorize application')}
          title={t('oauth2_consent_title', 'Authorize application')}
          alerts={
            <Alert severity="error" data-cy="oauth2-consent-error">
              <T
                keyName="oauth2_consent_error"
                defaultValue="Could not load the authorization request."
              />
            </Alert>
          }
          primaryContent={null}
        />
      </DashboardPage>
    );
  }

  if (
    !info ||
    (requestsOrganizationScopes &&
      (!organizationChoice || !organizationsLoadable.data))
  ) {
    return <FullPageLoading />;
  }

  const chosenOrganization = chosenOrganizationOf(organizationChoice);
  const organizationNotes = consentOrganizationNotes({
    organizationChoice,
    projectChoice,
    roleHoldsNoRequestedOrganizationScope,
    requestsProjectCreation: info.organizationScopes.includes(
      PROJECT_CREATION_SCOPE
    ),
  });

  const unverified = info.verified === false;

  return (
    <DashboardPage hideQuickStart>
      <CompactView
        windowTitle={t('oauth2_consent_title', 'Authorize application')}
        // An unverified client's name is attacker-chosen, and CompactView renders the title and subtitle above
        // primaryContent: naming it here would place it before the warning.
        title={
          <span
            data-cy="oauth2-consent-title"
            data-cy-app-name={unverified ? undefined : info.appName}
          >
            {unverified ? (
              <T keyName="oauth2_consent_heading" defaultValue="Allow access" />
            ) : (
              <T
                keyName="oauth2_consent_heading_app"
                defaultValue="{appName} wants access"
                params={{ appName: info.appName }}
              />
            )}
          </span>
        }
        subtitle={
          unverified ? undefined : (
            <span data-cy="oauth2-consent-subtitle">
              <T
                keyName="oauth2_consent_review_subtitle"
                defaultValue="Review what it will be able to do."
              />
            </span>
          )
        }
        primaryContent={
          <Box data-cy="oauth2-consent">
            <ConsentAppNotice info={info} unverified={unverified} />
            {isRequestedProjectInaccessible(info) && (
              <Alert
                severity="warning"
                data-cy="oauth2-consent-project-inaccessible"
                sx={{ mb: 2 }}
              >
                <T
                  keyName="oauth2_consent_project_inaccessible"
                  defaultValue="The site requested a project you can't edit on this account, so in-context editing won't work here. Sign in with an account that has access, or ask the project's team to add you."
                />
              </Alert>
            )}
            {organizationChoice && (
              <ConsentOrganizationPicker
                value={organizationChoice}
                onChange={changeOrganization}
                defaultOrganization={defaultOrganization}
                hasOneOrganization={hasOneOrganization}
              />
            )}
            {organizationChoice && (
              <ConsentOrganizationPermissions
                offeredScopes={grantableOrganizationScopes}
                selectedScopes={selectedOrganizationScopes}
                onSelectedScopesChange={setSelectedOrganizationScopes}
                notes={organizationNotes}
              />
            )}
            <ConsentProjectPicker
              key={chosenOrganization?.id ?? 'all'}
              value={projectChoice}
              onChange={setProjectChoice}
              organizationId={chosenOrganization?.id}
              {...consentProjectPickerLabels(
                organizationChoice,
                hasOneOrganization
              )}
            />
            <ConsentPermissions
              title={
                organizationChoice && (
                  <T
                    keyName="oauth2_consent_project_permissions_title"
                    defaultValue="Project permissions"
                  />
                )
              }
              requestedScopes={projectScopes}
              requiredScopes={info.requiredScopes}
              selectedScopes={selectedScopes}
              onSelectedScopesChange={setSelectedScopes}
            />
            <StyledButtons>
              <LoadingButton
                variant="outlined"
                color="secondary"
                data-cy="oauth2-consent-deny"
                loading={submitting}
                onClick={deny}
              >
                <T keyName="oauth2_consent_deny" defaultValue="Deny" />
              </LoadingButton>
              <LoadingButton
                variant="contained"
                color="primary"
                data-cy="oauth2-consent-allow"
                loading={submitting}
                disabled={
                  approvedScopes.length === 0 ||
                  !isChoiceComplete(projectChoice)
                }
                onClick={allow}
              >
                <T keyName="oauth2_consent_allow" defaultValue="Allow" />
              </LoadingButton>
            </StyledButtons>
          </Box>
        }
      />
    </DashboardPage>
  );
};

export default OAuth2ConsentView;
