import { createContext, useContext } from 'react';
import { useTranslate } from '@tolgee/react';

import { useProject } from 'tg.hooks/useProject';
import { components } from 'tg.service/apiSchema.generated';
import { useApiMutation } from 'tg.service/http/useQueryApi';
import { useErrorTranslation } from 'tg.translationTools/useErrorTranslation';

export type GitProviderType =
  components['schemas']['GitRepositoryConnectionModel']['provider'];

/** Names a repository at its provider: its id there and, where one is used, the access token. */
export type GitRepositoryTarget = {
  provider: GitProviderType;
  repositoryId: number;
  accessTokenId?: number;
};

/** The provider of the repository a part of the page is about. It decides between "pull request" and "merge request". */
export const GitProviderContext = createContext<GitProviderType>('GITHUB');

export const useGitProvider = () => useContext(GitProviderContext);

/** GitLab is reached with an access token, so two failures read differently there. */
export const useGitErrorTranslation = () => {
  const { t } = useTranslate();
  const translateError = useErrorTranslation();
  const provider = useGitProvider();
  return (code: string, params?: string[]) => {
    if (provider === 'GITLAB' && code === 'git_provider_access_lost') {
      return t('git_access_token_stopped', 'The access token stopped working');
    }
    if (provider === 'GITLAB' && code === 'git_branch_protected') {
      return t(
        'git_branch_protected_gitlab',
        'The branch is protected. Allow the access token to push to it, or change the push method to Merge request'
      );
    }
    return translateError(code, params);
  };
};

/** How the provider writes the number of a pull request: `#12` on GitHub, `!12` on GitLab. */
export const pullRequestReference = (
  provider: GitProviderType,
  number: number | undefined
) => `${provider === 'GITLAB' ? '!' : '#'}${number}`;

export const gitRepositoryQuery = (repository: GitRepositoryTarget) => ({
  provider: repository.provider,
  accessTokenId: repository.accessTokenId,
});

/**
 * Remembers which project started the trip to GitHub, because GitHub returns to one fixed address.
 * Kept per browser tab: a second tab that starts its own trip must not change where this one returns.
 */
export const GIT_CONNECT_PROJECT_KEY = 'gitConnectProjectId';

/** Says why the user went to GitHub, so the return knows whether to open the Connect dialog. */
export const GIT_CONNECT_INTENT_KEY = 'gitConnectIntent';
export const GIT_CONNECT_INTENT_RECONNECT = 'reconnect';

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

  function go(
    mutation: typeof authorizeUrl | typeof installUrl,
    intent?: typeof GIT_CONNECT_INTENT_RECONNECT
  ) {
    mutation.mutate(
      { path: { projectId: project.id } },
      {
        onSuccess(data) {
          sessionStorage.setItem(GIT_CONNECT_PROJECT_KEY, String(project.id));
          if (intent) {
            sessionStorage.setItem(GIT_CONNECT_INTENT_KEY, intent);
          } else {
            sessionStorage.removeItem(GIT_CONNECT_INTENT_KEY);
          }
          window.location.href = data.url;
        },
      }
    );
  }

  return {
    signIn: () => go(authorizeUrl),
    changeAccess: () => go(installUrl),
    reconnect: () => go(installUrl, GIT_CONNECT_INTENT_RECONNECT),
    isLoading: authorizeUrl.isLoading || installUrl.isLoading,
  };
};
