import React from 'react';
import { T, useTranslate } from '@tolgee/react';
import {
  Box,
  FormControlLabel,
  Radio,
  RadioGroup,
  Typography,
  styled,
} from '@mui/material';

import { StyledSectionTitle } from 'tg.component/security/oauth2/ConsentPermissions';
import { ProjectSearchSelect } from 'tg.component/projectSearchSelect/ProjectSearchSelect';
import { Project } from 'tg.component/projectSearchSelect/types';
import { ProjectChoice } from './consentProjectChoice';

const StyledSelect = styled(ProjectSearchSelect)`
  margin-left: ${({ theme }) => theme.spacing(4)};
`;

type Props = {
  value: ProjectChoice;
  onChange: (value: ProjectChoice) => void;
  /** Present when the screen offers an organization choice. Null stands for all organizations. */
  organization?: { id: number; name: string } | null;
  /** Names the organization in the "all projects" option. */
  namesOrganization?: boolean;
};

export const ConsentProjectPicker: React.FC<Props> = ({
  value,
  onChange,
  organization,
  namesOrganization,
}) => {
  const { t } = useTranslate();

  const handleProjectChange = (projects: Project[]) =>
    onChange({ kind: 'one', project: projects[0] ?? null });

  return (
    <Box data-cy="oauth2-consent-project">
      {organization !== undefined && (
        <StyledSectionTitle sx={{ mt: 2 }}>
          <T keyName="oauth2_consent_projects_title" defaultValue="Projects" />
        </StyledSectionTitle>
      )}
      <RadioGroup
        value={value.kind === 'unset' ? '' : value.kind}
        onChange={(e) =>
          onChange(
            e.target.value === 'all'
              ? { kind: 'all' }
              : { kind: 'one', project: null }
          )
        }
      >
        <FormControlLabel
          value="one"
          disabled={organization === null}
          control={<Radio data-cy="oauth2-consent-project-one" />}
          label={
            <>
              <T
                keyName="oauth2_consent_single_project_option"
                defaultValue="A single project"
              />
              {organization === null && (
                <Typography variant="body2" component="div">
                  <T
                    keyName="oauth2_consent_single_project_needs_organization"
                    defaultValue="Pick a single organization first"
                  />
                </Typography>
              )}
            </>
          }
        />
        {value.kind === 'one' && (
          <StyledSelect
            single
            organizationId={organization?.id}
            label={t('oauth2_consent_project_label', 'Project')}
            value={value.project ? [value.project] : []}
            onChange={handleProjectChange}
          />
        )}
        <FormControlLabel
          value="all"
          control={<Radio data-cy="oauth2-consent-project-all" />}
          label={
            organization && namesOrganization ? (
              <T
                keyName="oauth2_consent_all_projects_in_organization_option"
                defaultValue="All projects in {organization}"
                params={{ organization: organization.name }}
              />
            ) : (
              <T
                keyName="oauth2_consent_all_projects_option"
                defaultValue="All projects"
              />
            )
          }
        />
      </RadioGroup>
    </Box>
  );
};
