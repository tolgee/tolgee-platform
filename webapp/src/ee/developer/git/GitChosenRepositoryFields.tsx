import { ReactNode } from 'react';
import { Box, MenuItem, styled, Typography } from '@mui/material';
import { useTranslate } from '@tolgee/react';
import { useFormikContext } from 'formik';

import { Select } from 'tg.component/common/form/fields/Select';
import { LabelHint } from 'tg.component/common/LabelHint';
import { StyledInputLabel } from 'tg.component/common/TextField';
import { useProject } from 'tg.hooks/useProject';
import { components } from 'tg.service/apiSchema.generated';
import { useBranchesService } from 'tg.views/projects/translations/context/services/useBranchesService';

import { GitAdvancedSettings } from 'tg.ee.module/developer/git/GitAdvancedSettings';
import { GitBranchArrow } from 'tg.ee.module/developer/git/GitBranchArrow';
import { GitRepositoryTarget } from 'tg.ee.module/developer/git/gitConnect';
import { GitConnectValues } from 'tg.ee.module/developer/git/gitConnectValues';
import { GitPushMethodField } from 'tg.ee.module/developer/git/GitPushMethodField';
import { GIT_SCHEDULES } from 'tg.ee.module/developer/git/gitSchedule';
import { GitScheduleHint } from 'tg.ee.module/developer/git/GitScheduleHint';
import { GitScheduleLabel } from 'tg.ee.module/developer/git/GitScheduleLabel';
import { GitTolgeeBranchChip } from 'tg.ee.module/developer/git/GitTolgeeBranchChip';
import {
  GitFilesStatus,
  GitTranslationFiles,
} from 'tg.ee.module/developer/git/GitTranslationFiles';
import { StyledHelp } from 'tg.ee.module/developer/git/StyledHelp';

type ConnectionModel = components['schemas']['GitRepositoryConnectionModel'];
type LanguageModel = components['schemas']['LanguageModel'];

export const StyledWide = styled('div')`
  grid-column: 1 / span 2;
  display: grid;
`;

type Props = {
  repository: GitRepositoryTarget;
  branchOptions: string[];
  branchesFailed: boolean;
  isProtected: boolean;
  languages: LanguageModel[];
  connection?: ConnectionModel;
  noFiles: boolean;
  onFilesStatusChange: (status: GitFilesStatus) => void;
};

export const GitChosenRepositoryFields = ({
  repository,
  branchOptions,
  branchesFailed,
  isProtected,
  languages,
  connection,
  noFiles,
  onFilesStatusChange,
}: Props) => {
  const { t } = useTranslate();
  const { values, setFieldValue } = useFormikContext<GitConnectValues>();
  const project = useProject();
  const tolgeeBranches = useBranchesService({ projectId: project.id });
  const defaultTolgeeBranch = tolgeeBranches.default?.name;

  const branchLabel = defaultTolgeeBranch ? (
    <LabelHint
      title={
        connection
          ? t('git_connect_default_branch_hint_edit')
          : t('git_connect_default_branch_hint')
      }
    >
      {t('git_connect_default_branch')}
    </LabelHint>
  ) : (
    <LabelHint title={t('git_connect_branch_hint')}>
      {t('git_connect_branch')}
    </LabelHint>
  );

  const branchSelect = (label: ReactNode) => (
    <Select
      name="gitBranch"
      label={label}
      shrinkable
      disabled={Boolean(connection)}
      minHeight={false}
      data-cy="git-connect-branch-select"
    >
      {branchOptions.map((branch) => (
        <MenuItem key={branch} value={branch} data-cy="git-connect-branch-item">
          {branch}
        </MenuItem>
      ))}
    </Select>
  );

  return (
    <>
      <Box display="grid" alignContent="start">
        {defaultTolgeeBranch ? (
          <>
            <StyledInputLabel sx={{ mb: 0.5 }}>{branchLabel}</StyledInputLabel>
            <Box display="flex" alignItems="center" gap={1.5}>
              <GitTolgeeBranchChip name={defaultTolgeeBranch} size="default" />
              <GitBranchArrow />
              <Box flexGrow={1} minWidth={0} display="grid">
                {branchSelect(undefined)}
              </Box>
            </Box>
          </>
        ) : (
          branchSelect(branchLabel)
        )}
        {branchesFailed && (
          <StyledHelp sx={{ mt: 0.5 }} data-cy="git-connect-branches-error">
            {t('git_connect_branches_error', { provider: repository.provider })}
          </StyledHelp>
        )}
      </Box>

      <Box display="grid" alignContent="start">
        <GitPushMethodField
          value={values.pushMethod}
          onChange={(method) => setFieldValue('pushMethod', method)}
          gitBranch={values.gitBranch}
          isProtected={isProtected}
        />
      </Box>
      <StyledWide>
        <GitTranslationFiles
          key={`${repository.accessTokenId}:${repository.repositoryId}:${values.gitBranch}`}
          repository={repository}
          branch={values.gitBranch}
          detect={!connection}
          onStatusChange={onFilesStatusChange}
        />
      </StyledWide>

      <Select
        name="pushSchedule"
        label={
          <LabelHint title={t('git_connect_schedule_hint')}>
            {t('git_connect_schedule')}
          </LabelHint>
        }
        minHeight={false}
        renderValue={(schedule) => <GitScheduleLabel schedule={schedule} />}
        // As wide as the field, like every other select: the texts wrap inside it.
        MenuProps={{ PaperProps: { sx: { width: 'min-content' } } }}
        data-cy="git-connect-schedule-select"
      >
        {GIT_SCHEDULES.map((schedule) => (
          <MenuItem
            key={schedule}
            value={schedule}
            data-cy="git-connect-schedule-item"
            data-cy-schedule={schedule}
          >
            <Box display="grid" whiteSpace="normal">
              <GitScheduleLabel schedule={schedule} />
              <Typography variant="body2" color="text.secondary">
                <GitScheduleHint schedule={schedule} />
              </Typography>
            </Box>
          </MenuItem>
        ))}
      </Select>

      <Select
        name="pushKeys"
        label={t('git_connect_keys')}
        minHeight={false}
        data-cy="git-connect-keys-select"
      >
        <MenuItem
          value="ALL"
          data-cy="git-connect-keys-item"
          data-cy-keys="ALL"
        >
          {t('git_connect_keys_all')}
        </MenuItem>
        <MenuItem
          value="EXISTING"
          disabled={noFiles}
          sx={{ '&.Mui-disabled': { opacity: 1 } }}
          data-cy="git-connect-keys-item"
          data-cy-keys="EXISTING"
        >
          <Box display="grid">
            <Box component="span" color={noFiles ? 'text.disabled' : undefined}>
              {t('git_connect_keys_existing')}
            </Box>
            {noFiles && (
              <Typography variant="caption" color="text.secondary">
                {t('git_connect_keys_existing_no_files')}
              </Typography>
            )}
          </Box>
        </MenuItem>
      </Select>

      <StyledWide>
        <GitAdvancedSettings languages={languages} />
      </StyledWide>
    </>
  );
};
