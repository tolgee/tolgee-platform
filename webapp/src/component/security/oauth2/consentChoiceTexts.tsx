import React from 'react';
import { T } from '@tolgee/react';

import {
  OrganizationChoice,
  ProjectChoice,
  chosenOrganizationOf,
} from 'tg.component/security/oauth2/consentProjectChoice';

export const consentOrganizationNotes = ({
  organizationChoice,
  projectChoice,
  roleHoldsNoRequestedOrganizationScope,
}: {
  organizationChoice?: OrganizationChoice;
  projectChoice: ProjectChoice;
  roleHoldsNoRequestedOrganizationScope: boolean;
}): React.ReactNode[] => {
  const chosenOrganization = chosenOrganizationOf(organizationChoice);
  return [
    chosenOrganization && roleHoldsNoRequestedOrganizationScope && (
      <span
        key="unavailable"
        data-cy="oauth2-consent-organization-permissions-unavailable"
      >
        <T
          keyName="oauth2_consent_organization_scopes_unavailable"
          params={{ organization: chosenOrganization.name }}
        />
      </span>
    ),
    projectChoice.kind === 'one' && !roleHoldsNoRequestedOrganizationScope && (
      <span
        key="organization-scopes-off"
        data-cy="oauth2-consent-organization-scopes-off"
      >
        <T keyName="oauth2_consent_organization_scopes_off" />
      </span>
    ),
  ].filter(Boolean);
};

export const consentProjectPickerLabels = (
  organizationChoice: OrganizationChoice | undefined,
  hasOneOrganization: boolean
) => {
  const chosenOrganization = chosenOrganizationOf(organizationChoice);
  return {
    title: organizationChoice && <T keyName="oauth2_consent_projects_title" />,
    allProjectsLabel: chosenOrganization && !hasOneOrganization && (
      <T
        keyName="oauth2_consent_all_projects_in_organization_option"
        params={{ organization: chosenOrganization.name }}
      />
    ),
    singleProjectDisabledReason: organizationChoice?.kind === 'all' && (
      <T keyName="oauth2_consent_single_project_needs_organization" />
    ),
  };
};
