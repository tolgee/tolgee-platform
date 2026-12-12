import { useEffect, useState } from 'react';

import { components } from 'tg.service/apiSchema.generated';
import {
  ConsentOrganization,
  NO_CHOICE,
  OrganizationChoice,
  ProjectChoice,
  initialProjectChoice,
  offeredOrganizationScopes,
} from 'tg.component/security/oauth2/consentProjectChoice';

type ConsentInfo = components['schemas']['ConsentInfoModel'];

export const useConsentChoices = (
  info: ConsentInfo | undefined,
  ready: boolean,
  defaultOrganization: ConsentOrganization | undefined
) => {
  const [selectedScopes, setSelectedScopes] = useState<string[]>([]);
  const [selectedOrganizationScopes, setSelectedOrganizationScopes] = useState<
    string[]
  >([]);
  const [projectChoice, setProjectChoice] = useState<ProjectChoice>(NO_CHOICE);
  const [organizationChoice, setOrganizationChoice] =
    useState<OrganizationChoice>();

  const projectScopes =
    info?.scopes.filter((s) => !info.organizationScopes.includes(s)) ?? [];

  useEffect(() => {
    if (!info || !ready) {
      return;
    }
    setSelectedScopes(projectScopes);
    setSelectedOrganizationScopes(info.organizationScopes);
    const initial = initialProjectChoice(info, defaultOrganization);
    setProjectChoice(initial.project);
    setOrganizationChoice(initial.organization);
  }, [info, ready]);

  const changeOrganization = (choice: OrganizationChoice) => {
    setOrganizationChoice(choice);
    if (choice.kind === 'all') {
      setProjectChoice({ kind: 'all' });
    } else if (projectChoice.kind === 'one') {
      setProjectChoice({ kind: 'one', project: null });
    }
  };

  const offeredFor = (project: ProjectChoice) =>
    info && organizationChoice
      ? offeredOrganizationScopes({
          requested: info.organizationScopes,
          scopesByRole: info.organizationScopesByRole,
          organization: organizationChoice,
          project,
        })
      : [];
  const grantableOrganizationScopes = offeredFor(projectChoice);

  return {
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
    roleHoldsNoRequestedOrganizationScope:
      offeredFor({ kind: 'all' }).length === 0,
    approvedScopes: [
      ...selectedScopes,
      ...selectedOrganizationScopes.filter((s) =>
        grantableOrganizationScopes.includes(s)
      ),
    ],
  };
};
