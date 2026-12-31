import { T } from '@tolgee/react';

import { isOpenState } from 'tg.ee.module/developer/git/gitBranchState';
import { GitProviderType } from 'tg.ee.module/developer/git/gitConnect';
import { components } from 'tg.service/apiSchema.generated';

type BranchModel = components['schemas']['GitBranchMappingModel'];

export const GitPushResult = ({
  before,
  after,
  provider,
}: {
  before: BranchModel;
  after: BranchModel;
  provider: GitProviderType;
}) => {
  const number = after.pullRequestNumber;
  const params = { provider, number: String(number) };
  if (!number || !isOpenState(after.pullRequestState)) {
    return <T keyName="git_status_up_to_date" />;
  }
  if (number !== before.pullRequestNumber) {
    return <T keyName="git_push_pull_request_opened" params={params} />;
  }
  if (after.lastPushedAt === before.lastPushedAt) {
    return <T keyName="git_push_pull_request_up_to_date" params={params} />;
  }
  return <T keyName="git_push_pull_request_updated" params={params} />;
};
