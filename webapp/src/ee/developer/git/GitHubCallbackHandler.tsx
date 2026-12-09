import { useEffect } from 'react';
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
  GIT_CONNECT_PROJECT_KEY,
} from './gitConnect';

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

  useEffect(() => {
    const projectId = Number(sessionStorage.getItem(GIT_CONNECT_PROJECT_KEY));
    if (!projectId) {
      history.replace(LINKS.PROJECTS.build());
      return;
    }
    const gitTab = LINKS.PROJECT_GIT.build({ [PARAMS.PROJECT_ID]: projectId });
    const isReconnect =
      sessionStorage.getItem(GIT_CONNECT_INTENT_KEY) ===
      GIT_CONNECT_INTENT_RECONNECT;
    sessionStorage.removeItem(GIT_CONNECT_INTENT_KEY);
    const { code, state } = search;

    if (typeof code !== 'string' || typeof state !== 'string') {
      if (search['setup_action'] === 'request') {
        requestMutation.mutate({ path: { projectId } });
        messageService.success(
          <T
            keyName="git_github_install_requested"
            defaultValue="An owner has to approve the app on GitHub first."
          />
        );
      }
      history.replace(gitTab);
      return;
    }

    returnMutation.mutate(
      {
        path: { projectId },
        content: { 'application/json': { code, state } },
      },
      {
        onSuccess() {
          if (isReconnect) {
            history.replace(gitTab);
            return;
          }
          history.replace(`${gitTab}?${GIT_CONNECT_OPEN_PARAM}=1`);
        },
        onError() {
          history.replace(gitTab);
        },
      }
    );
  }, []);

  return <FullPageLoading />;
};
