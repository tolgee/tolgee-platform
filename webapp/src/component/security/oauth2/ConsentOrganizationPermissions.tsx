import React, { ReactNode } from 'react';
import { T, useTranslate } from '@tolgee/react';
import { Box, Chip, Link, Typography } from '@mui/material';

import { Hierarchy } from 'tg.component/PermissionsSettings/Hierarchy';
import { useScopeTranslations } from 'tg.component/PermissionsSettings/useScopeTranslations';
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
import { PROJECT_CREATION_SCOPE } from 'tg.component/security/oauth2/consentProjectChoice';

const NO_DEPENDENCIES: HierarchyItem = { scope: 'admin', requires: [] };

type Props = {
  offeredScopes: string[];
  selectedScopes: string[];
  onSelectedScopesChange: (scopes: string[]) => void;
  notes: ReactNode[];
};

export const ConsentOrganizationPermissions: React.FC<Props> = ({
  offeredScopes,
  selectedScopes,
  onSelectedScopesChange,
  notes,
}) => {
  const { t } = useTranslate();
  const { getScopeTranslation } = useScopeTranslations();
  const [editing, setEditing] = React.useState(false);

  const groups: { label?: string; scopes: HierarchyType[] }[] = [
    {
      label: t('oauth2_consent_organization_group_projects', 'Projects'),
      scopes: [
        {
          value: PROJECT_CREATION_SCOPE,
          label: t('oauth2_consent_organization_scope_create', 'Create'),
        },
      ],
    },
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
  ];
  const grouped = groups.flatMap((group) =>
    group.scopes.map((scope) => scope.value)
  );
  const ungrouped: HierarchyType[] = offeredScopes
    .filter((scope) => !grouped.includes(scope as PermissionModelScope))
    .map((scope) => ({
      value: scope as PermissionModelScope,
      label: getScopeTranslation(scope as PermissionModelScope),
    }));
  const offered = (scope: HierarchyType) =>
    offeredScopes.includes(scope.value as string);
  const offeredGroups = [
    ...groups.map((group) => ({
      ...group,
      scopes: group.scopes.filter(offered),
    })),
    { scopes: ungrouped },
  ];
  const structure: HierarchyType[] = offeredGroups.flatMap(
    (group): HierarchyType[] => {
      if (!group.label || group.scopes.length === 1) {
        return group.scopes.map(({ value }) => ({ value }));
      }
      if (!group.scopes.length) return [];
      return [{ label: group.label, children: group.scopes }];
    }
  );

  return (
    <Box data-cy="oauth2-consent-organization-permissions">
      <StyledPermissionsHeader>
        <StyledSectionTitle>
          <T
            keyName="oauth2_consent_organization_scopes_title"
            defaultValue="Organization permissions"
          />
        </StyledSectionTitle>
        {offeredScopes.length > 0 &&
          (editing ? (
            <Link
              component="button"
              type="button"
              data-cy="oauth2-consent-organization-permissions-deselect-all"
              onClick={() => onSelectedScopesChange([])}
            >
              {t('oauth2_consent_deselect_all', 'Deselect all')}
            </Link>
          ) : (
            <Link
              component="button"
              type="button"
              data-cy="oauth2-consent-organization-permissions-modify"
              onClick={() => setEditing(true)}
            >
              {t('oauth2_consent_modify', 'Modify')}
            </Link>
          ))}
      </StyledPermissionsHeader>

      {!editing &&
        offeredGroups.map((group, i) => {
          const granted = group.scopes.filter((scope) =>
            selectedScopes.includes(scope.value as string)
          );
          return (
            granted.length > 0 && (
              <StyledGroup key={i}>
                {group.label && (
                  <StyledGroupLabel>
                    <T
                      keyName="oauth2_consent_scope_group_label"
                      defaultValue="{group}:"
                      params={{ group: group.label }}
                    />
                  </StyledGroupLabel>
                )}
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

      {notes.map((note, i) => (
        <Typography
          key={i}
          variant="body2"
          color="text.secondary"
          sx={{ mt: 1 }}
        >
          {note}
        </Typography>
      ))}
    </Box>
  );
};
