import { T } from '@tolgee/react';

import { confirmation } from 'tg.hooks/confirmation';
import { useProject } from 'tg.hooks/useProject';
import { useMessage } from 'tg.hooks/useSuccessMessage';
import { components } from 'tg.service/apiSchema.generated';
import { useApiMutation } from 'tg.service/http/useQueryApi';

type ConnectionModel = components['schemas']['GitRepositoryConnectionModel'];

/** Asks first, then disconnects the repository. */
export const useDisconnect = (
  connection: ConnectionModel | undefined,
  onDone?: () => void
) => {
  const project = useProject();
  const messaging = useMessage();

  const deleteMutation = useApiMutation({
    url: '/v2/projects/{projectId}/git-repositories/{connectionId}',
    method: 'delete',
    invalidatePrefix: '/v2/projects/{projectId}/git-repositories',
  });

  return () => {
    if (!connection) return;
    confirmation({
      title: <T keyName="git_disconnect_dialog_title" />,
      message: (
        <T
          keyName="git_disconnect_dialog_message"
          params={{
            provider: connection.provider,
            repository: connection.repositoryFullName,
            b: <b />,
          }}
        />
      ),
      onConfirm() {
        deleteMutation.mutate(
          { path: { projectId: project.id, connectionId: connection.id } },
          {
            onSuccess() {
              onDone?.();
              messaging.success(<T keyName="git_disconnect_success" />);
            },
          }
        );
      },
    });
  };
};

type BranchModel = components['schemas']['GitBranchMappingModel'];

/** Asks first, then stops pushing the Tolgee branch of a row. */
export const useDisconnectBranch = (
  connection: ConnectionModel,
  branch: BranchModel
) => {
  const project = useProject();
  const messaging = useMessage();

  const deleteMutation = useApiMutation({
    url: '/v2/projects/{projectId}/git-repositories/{connectionId}/branches/{branchMappingId}',
    method: 'delete',
    invalidatePrefix: '/v2/projects/{projectId}/git-repositories',
  });

  return () => {
    confirmation({
      title: <T keyName="git_branch_disconnect_dialog_title" />,
      message: (
        <T
          keyName="git_branch_disconnect_dialog_message"
          params={{ branch: branch.gitBranch, b: <b /> }}
        />
      ),
      onConfirm() {
        deleteMutation.mutate(
          {
            path: {
              projectId: project.id,
              connectionId: connection.id,
              branchMappingId: branch.id,
            },
          },
          {
            onSuccess() {
              messaging.success(<T keyName="git_branch_disconnect_success" />);
            },
          }
        );
      },
    });
  };
};
