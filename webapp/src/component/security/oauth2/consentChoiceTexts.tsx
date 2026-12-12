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
  requestsProjectCreation,
}: {
  organizationChoice?: OrganizationChoice;
  projectChoice: ProjectChoice;
  roleHoldsNoRequestedOrganizationScope: boolean;
  requestsProjectCreation: boolean;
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
          defaultValue="Not available in {organization}: managing glossaries and creating projects needs the maintainer or owner role."
          params={{ organization: chosenOrganization.name }}
        />
      </span>
    ),
    projectChoice.kind === 'one' &&
      !roleHoldsNoRequestedOrganizationScope &&
      requestsProjectCreation && (
        <span key="create-off" data-cy="oauth2-consent-create-projects-off">
          <T
            keyName="oauth2_consent_create_projects_off"
            defaultValue="Create projects is off: it needs access to all projects of the organization."
          />
        </span>
      ),
    organizationChoice?.kind === 'all' && (
      <T
        key="hint"
        keyName="oauth2_consent_organization_scopes_hint"
        defaultValue="Applies in every organization where your role allows it."
      />
    ),
  ].filter(Boolean);
};

export const consentProjectPickerLabels = (
  organizationChoice: OrganizationChoice | undefined,
  hasOneOrganization: boolean
) => {
  const chosenOrganization = chosenOrganizationOf(organizationChoice);
  return {
    title: organizationChoice && (
      <T keyName="oauth2_consent_projects_title" defaultValue="Projects" />
    ),
    allProjectsLabel: chosenOrganization && !hasOneOrganization && (
      <T
        keyName="oauth2_consent_all_projects_in_organization_option"
        defaultValue="All projects in {organization}"
        params={{ organization: chosenOrganization.name }}
      />
    ),
    singleProjectDisabledReason: organizationChoice?.kind === 'all' && (
      <T
        keyName="oauth2_consent_single_project_needs_organization"
        defaultValue="Pick a single organization first"
      />
    ),
  };
};
