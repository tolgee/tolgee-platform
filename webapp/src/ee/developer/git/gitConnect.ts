import { useProject } from 'tg.hooks/useProject';
import { useApiMutation } from 'tg.service/http/useQueryApi';

/** Remembers which project started the trip to GitHub, because GitHub returns to one fixed address. */
export const GIT_CONNECT_PROJECT_KEY = 'gitConnectProjectId';

/**
 * Sends the browser to GitHub: to sign in (the user's repositories get refreshed on return), or
 * to the app's install page (to install it or change which repositories it can see).
 */
export const useGoToGitHub = () => {
  const project = useProject();

  const authorizeUrl = useApiMutation({
    url: '/v2/projects/{projectId}/git-integration/github/authorize-url',
    method: 'get',
  });

  const installUrl = useApiMutation({
    url: '/v2/projects/{projectId}/git-integration/github/install-url',
    method: 'get',
  });

  function go(mutation: typeof authorizeUrl | typeof installUrl) {
    mutation.mutate(
      { path: { projectId: project.id } },
      {
        onSuccess(data) {
          localStorage.setItem(GIT_CONNECT_PROJECT_KEY, String(project.id));
          window.location.href = data.url;
        },
      }
    );
  }

  return {
    signIn: () => go(authorizeUrl),
    changeAccess: () => go(installUrl),
    isLoading: authorizeUrl.isLoading || installUrl.isLoading,
  };
};
