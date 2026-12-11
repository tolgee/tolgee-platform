import React from 'react';
import { useTranslate } from '@tolgee/react';
import { Box, Checkbox, FormControlLabel, Typography } from '@mui/material';

import { useScopeTranslations } from 'tg.component/PermissionsSettings/useScopeTranslations';
import { PermissionModelScope } from 'tg.component/PermissionsSettings/types';

type Props = {
  scopes: string[];
  selectedScopes: string[];
  onSelectedScopesChange: (scopes: string[]) => void;
};

export const ConsentOrganizationPermissions: React.FC<Props> = ({
  scopes,
  selectedScopes,
  onSelectedScopesChange,
}) => {
  const { t } = useTranslate();
  const { getScopeTranslation } = useScopeTranslations();

  if (scopes.length === 0) {
    return null;
  }

  const toggle = (scope: string, checked: boolean) =>
    onSelectedScopesChange(
      checked
        ? [...selectedScopes, scope]
        : selectedScopes.filter((s) => s !== scope)
    );

  return (
    <Box sx={{ mt: 2 }}>
      <Box sx={{ fontWeight: 600 }}>
        {t(
          'oauth2_consent_organization_scopes_title',
          'Organization permissions'
        )}
      </Box>
      <Typography variant="body2" color="text.secondary">
        {t(
          'oauth2_consent_organization_scopes_hint',
          'Applies to the organization of the selected project, or to all your organizations when you allow all projects.'
        )}
      </Typography>
      <Box sx={{ display: 'flex', flexDirection: 'column' }}>
        {scopes.map((scope) => (
          <FormControlLabel
            key={scope}
            label={getScopeTranslation(scope as PermissionModelScope)}
            control={
              <Checkbox
                size="small"
                data-cy="oauth2-consent-organization-scope"
                data-cy-scope={scope}
                checked={selectedScopes.includes(scope)}
                onChange={(_, checked) => toggle(scope, checked)}
              />
            }
          />
        ))}
      </Box>
    </Box>
  );
};
