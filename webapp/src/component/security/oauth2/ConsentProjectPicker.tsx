import React, { ReactNode } from 'react';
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
import { ProjectChoice } from 'tg.component/security/oauth2/consentProjectChoice';

const StyledSelect = styled(ProjectSearchSelect)`
  margin-left: ${({ theme }) => theme.spacing(4)};
`;

type Props = {
  value: ProjectChoice;
  onChange: (value: ProjectChoice) => void;
  organizationId?: number;
  title?: ReactNode;
  allProjectsLabel?: ReactNode;
  singleProjectDisabledReason?: ReactNode;
};

export const ConsentProjectPicker: React.FC<Props> = ({
  value,
  onChange,
  organizationId,
  title,
  allProjectsLabel,
  singleProjectDisabledReason,
}) => {
  const { t } = useTranslate();

  const handleProjectChange = (projects: Project[]) =>
    onChange({ kind: 'one', project: projects[0] ?? null });

  return (
    <Box data-cy="oauth2-consent-project">
      {title && <StyledSectionTitle sx={{ mt: 2 }}>{title}</StyledSectionTitle>}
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
          disabled={Boolean(singleProjectDisabledReason)}
          control={<Radio data-cy="oauth2-consent-project-one" />}
          label={
            <>
              <T
                keyName="oauth2_consent_single_project_option"
                defaultValue="A single project"
              />
              {singleProjectDisabledReason && (
                <Typography variant="body2" component="div">
                  {singleProjectDisabledReason}
                </Typography>
              )}
            </>
          }
        />
        {value.kind === 'one' && (
          <StyledSelect
            single
            organizationId={organizationId}
            label={t('oauth2_consent_project_label', 'Project')}
            value={value.project ? [value.project] : []}
            onChange={handleProjectChange}
          />
        )}
        <FormControlLabel
          value="all"
          control={<Radio data-cy="oauth2-consent-project-all" />}
          label={
            allProjectsLabel || (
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
