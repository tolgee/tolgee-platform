import { useEffect, useRef } from 'react';
import { useHistory } from 'react-router-dom';
import { T } from '@tolgee/react';

import { FullPageLoading } from 'tg.component/common/FullPageLoading';
import { LINKS, PARAMS } from 'tg.constants/links';
import { useUrlSearch } from 'tg.hooks/useUrlSearch';
import { useApiMutation } from 'tg.service/http/useQueryApi';
import { messageService } from 'tg.service/MessageService';

import {
  GIT_CONNECT_INTENT_KEY,
  GIT_CONNECT_INTENT_RECONNECT,
  GIT_CONNECT_INTENT_SIGN_IN,
  GIT_CONNECT_PROJECT_KEY,
} from 'tg.ee.module/developer/git/gitConnect';

export const GIT_CONNECT_OPEN_PARAM = 'connect';

export const GitHubCallbackHandler = () => {
  const search = useUrlSearch();
  const history = useHistory();

  const returnMutation = useApiMutation({
    url: '/v2/projects/{projectId}/git-integration/github/return',
    method: 'post',
  });

  const requestMutation = useApiMutation({
    url: '/v2/projects/{projectId}/git-integration/github/installation-request',
    method: 'post',
    invalidatePrefix:
      '/v2/projects/{projectId}/git-integration/github/installation-request',
  });

  const repositories = useApiMutation({
    url: '/v2/projects/{projectId}/git-integration/github/repositories',
    method: 'get',
  });

  const installationRequest = useApiMutation({
    url: '/v2/projects/{projectId}/git-integration/github/installation-request',
    method: 'get',
  });

  const installUrl = useApiMutation({
    url: '/v2/projects/{projectId}/git-integration/github/install-url',
    method: 'get',
  });

  /** The address to install the app at, when signing in brought no repository to connect. */
  async function installUrlIfNeeded(projectId: number) {
    const request = { path: { projectId } };
    if ((await repositories.mutateAsync(request)).length > 0) return undefined;
    if ((await installationRequest.mutateAsync(request)).waiting) {
      return undefined;
    }
    return (await installUrl.mutateAsync(request)).url;
  }

  // GitHub's code works once, and React's StrictMode runs this effect twice in development: a
  // second request would fail. It also detaches the callbacks given to `mutate` in between, so
  // the result is awaited instead.
  const handled = useRef(false);

  useEffect(() => {
    if (handled.current) return;
    handled.current = true;
    const projectId = Number(sessionStorage.getItem(GIT_CONNECT_PROJECT_KEY));
    if (!projectId) {
      history.replace(LINKS.PROJECTS.build());
      return;
    }
    const gitTab = LINKS.PROJECT_GIT.build({ [PARAMS.PROJECT_ID]: projectId });
    const intent = sessionStorage.getItem(GIT_CONNECT_INTENT_KEY);
    sessionStorage.removeItem(GIT_CONNECT_INTENT_KEY);
    const { code, state } = search;

    if (typeof code !== 'string' || typeof state !== 'string') {
      if (search['setup_action'] === 'request') {
        requestMutation.mutate({ path: { projectId } });
        messageService.success(<T keyName="git_github_install_requested" />);
      }
      history.replace(gitTab);
      return;
    }

    returnMutation
      .mutateAsync({
        path: { projectId },
        content: { 'application/json': { code, state } },
      })
      .then(async () => {
        if (intent === GIT_CONNECT_INTENT_RECONNECT) {
          history.replace(gitTab);
          return;
        }
        // Only after signing in: a return from the install page that brings nothing would
        // otherwise be sent there again and again.
        if (intent === GIT_CONNECT_INTENT_SIGN_IN) {
          const url = await installUrlIfNeeded(projectId);
          if (url) {
            window.location.replace(url);
            return;
          }
        }
        history.replace(`${gitTab}?${GIT_CONNECT_OPEN_PARAM}=1`);
      })
      .catch(() => history.replace(gitTab));
  }, []);

  return <FullPageLoading />;
};
