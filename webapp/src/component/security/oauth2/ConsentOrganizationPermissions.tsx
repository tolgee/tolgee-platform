import React from 'react';
import { T, useTranslate } from '@tolgee/react';
import { Box, Chip, Link, Typography } from '@mui/material';

import { Hierarchy } from 'tg.component/PermissionsSettings/Hierarchy';
import {
  HierarchyItem,
  HierarchyType,
  PermissionModelScope,
} from 'tg.component/PermissionsSettings/types';
import {
  StyledGroup,
  StyledGroupLabel,
  StyledPermissionsHeader,
  StyledSectionTitle,
} from 'tg.component/security/oauth2/ConsentPermissions';

const NO_DEPENDENCIES: HierarchyItem = { scope: 'admin', requires: [] };

type Props = {
  requestedScopes: string[];
  offeredScopes: string[];
  /** The user's role in the chosen organization holds none of the requested scopes. */
  unavailable: boolean;
  selectedScopes: string[];
  onSelectedScopesChange: (scopes: string[]) => void;
  /** Absent when the grant covers all organizations. */
  organizationName?: string;
  singleProject: boolean;
};

export const ConsentOrganizationPermissions: React.FC<Props> = ({
  requestedScopes,
  offeredScopes,
  unavailable,
  selectedScopes,
  onSelectedScopesChange,
  organizationName,
  singleProject,
}) => {
  const { t } = useTranslate();
  const [editing, setEditing] = React.useState(false);

  const groups: { label: string; scopes: HierarchyType[] }[] = [
    {
      label: t('oauth2_consent_organization_group_glossaries', 'Glossaries'),
      scopes: [
        {
          value: 'organization-glossaries.manage',
          label: t('oauth2_consent_organization_scope_manage', 'Manage'),
        },
        {
          value: 'organization-glossary-terms.manage',
          label: t(
            'oauth2_consent_organization_scope_manage_terms',
            'Manage terms'
          ),
        },
      ],
    },
    {
      label: t('oauth2_consent_projects_title', 'Projects'),
      scopes: [
        {
          value: 'organization-projects.create',
          label: t('oauth2_consent_organization_scope_create', 'Create'),
        },
      ],
    },
  ];
  const offered = (scope: HierarchyType) =>
    offeredScopes.includes(scope.value as string);
  const [glossaries, projects] = groups.map((group) => ({
    ...group,
    scopes: group.scopes.filter(offered),
  }));

  const structure: HierarchyType[] = [
    ...(glossaries.scopes.length
      ? [{ label: glossaries.label, children: glossaries.scopes }]
      : []),
    ...projects.scopes.map(({ value }) => ({ value })),
  ];

  const createProjectsOff =
    singleProject &&
    !unavailable &&
    requestedScopes.includes('organization-projects.create');

  return (
    <Box data-cy="oauth2-consent-organization-permissions">
      <StyledPermissionsHeader>
        <StyledSectionTitle>
          <T
            keyName="oauth2_consent_organization_scopes_title"
            defaultValue="Organization permissions"
          />
        </StyledSectionTitle>
        {offeredScopes.length > 0 && (
          <Link
            component="button"
            type="button"
            data-cy="oauth2-consent-organization-permissions-modify"
            onClick={() => setEditing(!editing)}
          >
            {editing
              ? t('oauth2_consent_modify_done', 'Done')
              : t('oauth2_consent_modify', 'Modify')}
          </Link>
        )}
      </StyledPermissionsHeader>

      {!editing &&
        [glossaries, projects].map((group) => {
          const granted = group.scopes.filter((scope) =>
            selectedScopes.includes(scope.value as string)
          );
          return (
            granted.length > 0 && (
              <StyledGroup key={group.label}>
                <StyledGroupLabel>
                  <T
                    keyName="oauth2_consent_scope_group_label"
                    defaultValue="{group}:"
                    params={{ group: group.label }}
                  />
                </StyledGroupLabel>
                {granted.map((scope) => (
                  <Chip
                    key={scope.value}
                    size="small"
                    data-cy="oauth2-consent-organization-scope"
                    data-cy-scope={scope.value}
                    label={scope.label}
                  />
                ))}
              </StyledGroup>
            )
          );
        })}

      {editing && offeredScopes.length > 0 && (
        <Box sx={{ mt: 1 }}>
          {structure.map((structureItem, i) => (
            <Hierarchy
              key={i}
              structure={structureItem}
              dependencies={NO_DEPENDENCIES}
              state={{ scopes: selectedScopes as PermissionModelScope[] }}
              onChange={(data) => onSelectedScopesChange(data.scopes)}
            />
          ))}
        </Box>
      )}

      {unavailable && (
        <Typography
          variant="body2"
          color="text.secondary"
          sx={{ mt: 1 }}
          data-cy="oauth2-consent-organization-permissions-unavailable"
        >
          <T
            keyName="oauth2_consent_organization_scopes_unavailable"
            defaultValue="Not available: you are a member of {organization}. Managing glossaries and creating projects needs the maintainer or owner role."
            params={{ organization: organizationName }}
          />
        </Typography>
      )}
      {createProjectsOff && (
        <Typography
          variant="body2"
          color="text.secondary"
          sx={{ mt: 1 }}
          data-cy="oauth2-consent-create-projects-off"
        >
          <T
            keyName="oauth2_consent_create_projects_off"
            defaultValue="Create projects is off: it needs access to all projects of the organization."
          />
        </Typography>
      )}
      {organizationName === undefined && (
        <Typography variant="body2" color="text.secondary" sx={{ mt: 1 }}>
          <T
            keyName="oauth2_consent_organization_scopes_hint"
            defaultValue="Applies in every organization where your role allows it."
          />
        </Typography>
      )}
    </Box>
  );
};
