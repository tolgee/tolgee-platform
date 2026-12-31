import { StateType } from 'tg.constants/translationStates';
import { components } from 'tg.service/apiSchema.generated';

import { GitPushMethod } from 'tg.ee.module/developer/git/GitPushMethodField';
import { GitPushSchedule } from 'tg.ee.module/developer/git/gitSchedule';

export type GitConnectValues = {
  repositoryId: number | '';
  accessTokenId?: number;
  gitBranch: string;
  pushMethod: GitPushMethod;
  path: string;
  format: string;
  pushSchedule: GitPushSchedule;
  commitMessage: string;
  languages: string[];
  states: StateType[];
  tagsIn: string[];
  tagsNotIn: string[];
  pushKeys: components['schemas']['GitRepositoryConnectionModel']['pushKeys'];
};
