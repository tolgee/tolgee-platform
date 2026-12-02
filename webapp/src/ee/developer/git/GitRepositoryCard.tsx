import { Box, Button, Link, styled, Typography } from '@mui/material';
import { T, useTranslate } from '@tolgee/react';
import {
  AlertCircle,
  CheckCircle,
  Clock,
  GitPullRequest,
  LinkExternal01,
} from '@untitled-ui/icons-react';

import LoadingButton from 'tg.component/common/form/LoadingButton';
import { GitHub } from 'tg.component/CustomIcons';
import { confirmation } from 'tg.hooks/confirmation';
import { useProject } from 'tg.hooks/useProject';
import { useMessage } from 'tg.hooks/useSuccessMessage';
import { useTimeDistance } from 'tg.hooks/useTimeDistance';
import { components } from 'tg.service/apiSchema.generated';
import { useApiMutation } from 'tg.service/http/useQueryApi';
import { TranslatedError } from 'tg.translationTools/TranslatedError';

import { GitBranchChip } from './GitBranchChip';
import { findGitFormat } from './gitFormats';

type ConnectionModel = components['schemas']['GitRepositoryConnectionModel'];
type BranchModel = components['schemas']['GitBranchMappingModel'];

const LIST_URL = '/v2/projects/{projectId}/git-repositories';

const StyledCard = styled('div')`
  border-radius: ${({ theme }) => theme.shape.borderRadius}px;
  border: 1px solid ${({ theme }) => theme.palette.divider};
  background: ${({ theme }) => theme.palette.background.paper};
`;

const StyledHeader = styled('div')`
  display: flex;
  align-items: center;
  gap: ${({ theme }) => theme.spacing(2)};
  padding: ${({ theme }) => theme.spacing(1, 2)};
  min-height: 46px;
`;

const StyledRow = styled('div')`
  display: flex;
  align-items: center;
  gap: ${({ theme }) => theme.spacing(2)};
  padding: ${({ theme }) => theme.spacing(1.25, 2)};
  border-top: 1px solid ${({ theme }) => theme.palette.divider};
`;

const StyledStatus = styled('span')`
  display: inline-flex;
  align-items: center;
  gap: ${({ theme }) => theme.spacing(0.75)};
  font-weight: 500;
`;

const StyledNote = styled('div')`
  ${({ theme }) => theme.typography.body2};
  color: ${({ theme }) => theme.palette.text.secondary};
`;

const StyledPullRequestLink = styled(Link)`
  display: inline-flex;
  align-items: center;
  gap: ${({ theme }) => theme.spacing(0.5)};
  margin-right: ${({ theme }) => theme.spacing(0.75)};
  color: ${({ theme }) => theme.palette.text.primary};
`;

type Props = {
  data: ConnectionModel;
  canPush: boolean;
  canManage: boolean;
};

export const GitRepositoryCard = ({ data, canPush, canManage }: Props) => {
  const project = useProject();
  const messaging = useMessage();
  const format = findGitFormat(data.format, data.structureDelimiter);

  const deleteMutation = useApiMutation({
    url: '/v2/projects/{projectId}/git-repositories/{connectionId}',
    method: 'delete',
    invalidatePrefix: LIST_URL,
  });

  function handleDisconnect() {
    confirmation({
      title: (
        <T
          keyName="git_disconnect_dialog_title"
          defaultValue="Disconnect repository"
        />
      ),
      message: (
        <T
          keyName="git_disconnect_dialog_message"
          defaultValue="Tolgee stops opening pull requests in <b>{repository}</b>. Open pull requests stay as they are."
          params={{ repository: data.repositoryFullName, b: <b /> }}
        />
      ),
      onConfirm() {
        deleteMutation.mutate(
          { path: { projectId: project.id, connectionId: data.id } },
          {
            onSuccess() {
              messaging.success(
                <T
                  keyName="git_disconnect_success"
                  defaultValue="Repository disconnected"
                />
              );
            },
          }
        );
      },
    });
  }

  return (
    <StyledCard
      data-cy="git-repository-card"
      data-cy-name={data.repositoryFullName}
    >
      <StyledHeader>
        <GitHub width={20} height={20} />
        <Typography fontWeight={700} noWrap>
          {data.repositoryFullName}
        </Typography>
        <Typography
          variant="body2"
          color="text.secondary"
          noWrap
          flexGrow={1}
          textAlign="right"
        >
          {format?.name ?? data.format}
        </Typography>
        {canManage && (
          <Button
            size="small"
            onClick={handleDisconnect}
            data-cy="git-disconnect-button"
          >
            <T keyName="git_disconnect_button" defaultValue="Disconnect" />
          </Button>
        )}
      </StyledHeader>
      {data.branches.map((branch) => (
        <BranchRow
          key={branch.id}
          connection={data}
          branch={branch}
          canPush={canPush}
        />
      ))}
    </StyledCard>
  );
};

type BranchRowProps = {
  connection: ConnectionModel;
  branch: BranchModel;
  canPush: boolean;
};

const BranchRow = ({ connection, branch, canPush }: BranchRowProps) => {
  const project = useProject();
  const messaging = useMessage();
  const { t } = useTranslate();

  const pushMutation = useApiMutation({
    url: '/v2/projects/{projectId}/git-repositories/{connectionId}/branches/{branchMappingId}/push',
    method: 'post',
    invalidatePrefix: LIST_URL,
  });

  function handlePush() {
    pushMutation.mutate(
      {
        path: {
          projectId: project.id,
          connectionId: connection.id,
          branchMappingId: branch.id,
        },
      },
      {
        onSuccess(result) {
          if (result.lastError) {
            messaging.error(<TranslatedError code={result.lastError} />);
            return;
          }
          messaging.success(
            <PushResult
              number={result.pullRequestNumber}
              isNew={result.pullRequestNumber !== branch.pullRequestNumber}
            />
          );
        },
      }
    );
  }

  return (
    <StyledRow data-cy="git-branch-row" data-cy-branch={branch.gitBranch}>
      <Box flexGrow={1} minWidth={0} display="grid" gap={0.5}>
        <Box display="flex" alignItems="center" gap={1.5} flexWrap="wrap">
          <GitBranchChip name={branch.gitBranch} />
          <BranchStatus
            branch={branch}
            repository={connection.repositoryFullName}
          />
        </Box>
        <BranchNote branch={branch} />
      </Box>
      <LoadingButton
        size="small"
        color="primary"
        onClick={handlePush}
        loading={pushMutation.isLoading}
        disabled={!canPush}
        data-cy="git-push-button"
      >
        {branch.pullRequestNumber
          ? t('git_update_pull_request_button', 'Update PR')
          : t('git_push_button', 'Push now')}
      </LoadingButton>
    </StyledRow>
  );
};

const PushResult = ({ number, isNew }: { number?: number; isNew: boolean }) => {
  if (!number) {
    return <T keyName="git_status_up_to_date" defaultValue="Up to date" />;
  }
  if (isNew) {
    return (
      <T
        keyName="git_push_pull_request_opened"
        defaultValue="Pull request #{number} opened"
        params={{ number: String(number) }}
      />
    );
  }
  return (
    <T
      keyName="git_push_pull_request_updated"
      defaultValue="Pull request #{number} updated"
      params={{ number: String(number) }}
    />
  );
};

type StatusKind = 'failing' | 'pull-request' | 'up-to-date' | 'never';

function statusOf(branch: BranchModel): StatusKind {
  if (branch.lastError) return 'failing';
  if (branch.pullRequestNumber && branch.pullRequestUrl) return 'pull-request';
  if (branch.lastPushedAt) return 'up-to-date';
  return 'never';
}

const BranchStatus = ({
  branch,
  repository,
}: {
  branch: BranchModel;
  repository: string;
}) => {
  const status = statusOf(branch);

  return (
    <StyledStatus
      sx={{ color: status === 'failing' ? 'error.main' : undefined }}
      data-cy="git-branch-status"
      data-cy-status={status}
    >
      {status === 'failing' && <AlertCircle width={18} height={18} />}
      {status === 'pull-request' && (
        <Box display="flex" color="info.main">
          <GitPullRequest width={18} height={18} />
        </Box>
      )}
      {status === 'up-to-date' && (
        <Box display="flex" color="success.main">
          <CheckCircle width={18} height={18} />
        </Box>
      )}
      {status === 'never' && (
        <Box display="flex" color="text.secondary">
          <Clock width={18} height={18} />
        </Box>
      )}
      {status === 'failing' && (
        <T
          keyName="git_status_failing"
          defaultValue="Can't push to {repository}"
          params={{ repository }}
        />
      )}
      {status === 'pull-request' && (
        <T keyName="git_status_pull_request_open" defaultValue="PR open" />
      )}
      {status === 'up-to-date' && (
        <T keyName="git_status_up_to_date" defaultValue="Up to date" />
      )}
      {status === 'never' && (
        <T
          keyName="git_status_not_pushed"
          defaultValue="Waiting for the first push."
        />
      )}
    </StyledStatus>
  );
};

const BranchNote = ({ branch }: { branch: BranchModel }) => {
  const timeDistance = useTimeDistance();
  const status = statusOf(branch);

  if (status === 'failing') {
    return (
      <>
        <StyledNote>
          <TranslatedError code={branch.lastError!} />
        </StyledNote>
        {branch.lastErrorDetail && (
          <StyledNote>{branch.lastErrorDetail}</StyledNote>
        )}
      </>
    );
  }

  if (status === 'pull-request') {
    return (
      <StyledNote>
        <StyledPullRequestLink
          href={branch.pullRequestUrl}
          target="_blank"
          rel="noopener noreferrer"
          underline="always"
          data-cy="git-pull-request-link"
        >
          #{branch.pullRequestNumber}
          <LinkExternal01 width={13} height={13} />
        </StyledPullRequestLink>
        <T
          keyName="git_status_updated_at"
          defaultValue="updated {time}"
          params={{ time: timeDistance(branch.lastPushedAt!) }}
        />
      </StyledNote>
    );
  }

  if (status === 'up-to-date') {
    return (
      <StyledNote>
        <T
          keyName="git_status_pushed_at"
          defaultValue="pushed {time}"
          params={{ time: timeDistance(branch.lastPushedAt!) }}
        />
      </StyledNote>
    );
  }

  return null;
};
