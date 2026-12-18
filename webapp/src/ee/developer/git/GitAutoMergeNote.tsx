import { styled } from '@mui/material';
import { useTranslate } from '@tolgee/react';

import { useGitProvider } from 'tg.ee.module/developer/git/gitConnect';
import { components } from 'tg.service/apiSchema.generated';

type BranchModel = components['schemas']['GitBranchMappingModel'];

const StyledDot = styled('span')`
  margin: ${({ theme }) => theme.spacing(0, 0.75)};
`;

const StyledAutoMerge = styled('span')`
  &[data-cy-blocker='CHECKS_FAILED'],
  &[data-cy-blocker='CONFLICT'],
  &[data-cy-blocker='BEHIND'],
  &[data-cy-blocker='OTHER_CHANGES'],
  &[data-cy-blocker='OTHER'] {
    color: ${({ theme }) => theme.palette.warning.main};
  }
`;

export const GitAutoMergeNote = ({
  branch,
  separated = true,
}: {
  branch: BranchModel;
  /** A text stands before the note in the same line. */
  separated?: boolean;
}) => {
  const provider = useGitProvider();
  const { t } = useTranslate();
  const texts: Record<NonNullable<BranchModel['mergeBlocker']>, string> = {
    CHECKS_RUNNING: t('git_auto_merge_waiting'),
    CHECKS_FAILED: t('git_auto_merge_checks_failed'),
    NEEDS_APPROVAL: t('git_auto_merge_needs_approval'),
    CONFLICT: t('git_auto_merge_conflict', { branch: branch.gitBranch }),
    BEHIND: t('git_auto_merge_behind', {
      branch: branch.gitBranch,
    }),
    OTHER_CHANGES: t('git_auto_merge_other_changes'),
    OTHER: t('git_auto_merge_blocked', { provider }),
  };
  if (branch.pushMethod !== 'PULL_REQUEST_AUTO_MERGE') return null;
  return (
    <>
      {separated && <StyledDot aria-hidden>·</StyledDot>}
      <StyledAutoMerge
        data-cy="git-auto-merge-note"
        data-cy-blocker={branch.mergeBlocker ?? 'CHECKS_RUNNING'}
      >
        {texts[branch.mergeBlocker ?? 'CHECKS_RUNNING']}
      </StyledAutoMerge>
    </>
  );
};
