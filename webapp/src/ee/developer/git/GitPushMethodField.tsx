import { Box, MenuItem, Tooltip, Typography, useTheme } from '@mui/material';
import { T, useTranslate } from '@tolgee/react';
import { AlertTriangle } from '@untitled-ui/icons-react';

import { Select } from 'tg.component/common/Select';
import { PullRequestTextLink } from 'tg.component/PullRequestTextLink';
import { confirmation } from 'tg.hooks/confirmation';
import { components } from 'tg.service/apiSchema.generated';

import { isOpenState } from 'tg.ee.module/developer/git/gitBranchState';
import {
  GitProviderType,
  useGitProvider,
} from 'tg.ee.module/developer/git/gitConnect';

type BranchModel = components['schemas']['GitBranchMappingModel'];
export type GitPushMethod = BranchModel['pushMethod'];

const METHODS: GitPushMethod[] = [
  'PULL_REQUEST',
  'PULL_REQUEST_AUTO_MERGE',
  'COMMIT',
];

type Props = {
  value: GitPushMethod;
  onChange: (method: GitPushMethod) => void;
  gitBranch: string;
  /** The provider refuses commits to the branch unless the app may bypass its protection. */
  isProtected: boolean;
};

export const GitPushMethodField = ({
  value,
  onChange,
  gitBranch,
  isProtected,
}: Props) => {
  const { t } = useTranslate();
  const theme = useTheme();
  const provider = useGitProvider();

  const labels: Record<GitPushMethod, string> = {
    PULL_REQUEST: t(
      'git_push_method_pull_request',
      '{provider, select, GITLAB {Merge request} other {Pull request}}',
      { provider }
    ),
    PULL_REQUEST_AUTO_MERGE: t(
      'git_push_method_auto_merge',
      '{provider, select, GITLAB {Merge request} other {Pull request}} with auto-merge',
      { provider }
    ),
    COMMIT: t('git_push_method_commit', 'Commit'),
  };
  const hints: Record<GitPushMethod, string> = {
    PULL_REQUEST: t(
      'git_push_method_pull_request_hint',
      'Opens a {provider, select, GITLAB {merge request} other {pull request}} for review.',
      { provider }
    ),
    PULL_REQUEST_AUTO_MERGE: t(
      'git_push_method_auto_merge_hint',
      'Merges by itself once checks and approvals pass.'
    ),
    COMMIT: t(
      'git_push_method_commit_hint',
      'No {provider, select, GITLAB {merge request} other {pull request}}. Changes are committed straight to the branch.',
      { provider }
    ),
  };
  const warning = t(
    'git_push_method_protected',
    '{provider, select, GITLAB {The {branch} branch is protected on GitLab. Commits fail unless the access token may push to it.} other {The {branch} branch is protected on GitHub. Commits fail unless the GitHub App may bypass the protection.}}',
    { provider, branch: gitBranch }
  );
  const warningIcon = (
    <AlertTriangle
      width={18}
      height={18}
      color={theme.palette.warning.main}
      style={{ flexShrink: 0 }}
    />
  );

  return (
    <Select
      label={t('git_push_method', 'Push method')}
      value={value}
      onChange={(e) => onChange(e.target.value as GitPushMethod)}
      minHeight={false}
      renderValue={(method) => (
        <Box display="flex" alignItems="center" gap={0.75}>
          {labels[method as GitPushMethod]}
          {method === 'COMMIT' && isProtected && (
            <Tooltip title={warning}>
              <Box display="inline-flex" data-cy="git-push-method-warning">
                {warningIcon}
              </Box>
            </Tooltip>
          )}
        </Box>
      )}
      // As wide as the field, like every other select: the texts wrap inside it.
      MenuProps={{ PaperProps: { sx: { width: 'min-content' } } }}
      data-cy="git-push-method-select"
      data-cy-method={value}
    >
      {METHODS.map((method) => (
        <MenuItem
          key={method}
          value={method}
          data-cy="git-push-method-item"
          data-cy-method={method}
        >
          <Box display="grid" whiteSpace="normal">
            <Box display="flex" alignItems="center" gap={0.75}>
              {labels[method]}
              {method === 'COMMIT' && isProtected && warningIcon}
            </Box>
            <Typography variant="body2" color="text.secondary">
              {hints[method]}
            </Typography>
            {method === 'COMMIT' && isProtected && (
              <Typography variant="body2" color="warning.main">
                {warning}
              </Typography>
            )}
          </Box>
        </MenuItem>
      ))}
    </Select>
  );
};

/** A branch that is committed to from now on gives up its open pull request, so that is asked first. */
export function confirmPushMethod(
  provider: GitProviderType,
  branch: BranchModel | undefined,
  method: GitPushMethod,
  proceed: () => void,
  cancel?: () => void
) {
  const closesPullRequest =
    branch !== undefined &&
    method === 'COMMIT' &&
    branch.pushMethod !== 'COMMIT' &&
    isOpenState(branch.pullRequestState);
  if (!closesPullRequest) return proceed();
  confirmation({
    title: (
      <T
        keyName="git_switch_to_commits_dialog_title"
        defaultValue="Switch to commits"
      />
    ),
    message: (
      <T
        keyName="git_switch_to_commits_dialog_message"
        defaultValue="{provider, select, GITLAB {MR <link>!{number}</link>} other {PR <link>#{number}</link>}} is open. It will be closed, and changes are committed straight to the branch."
        params={{
          provider,
          number: String(branch.pullRequestNumber),
          link: <PullRequestTextLink href={branch.pullRequestUrl} />,
        }}
      />
    ),
    onConfirm: proceed,
    onCancel: cancel,
  });
}
