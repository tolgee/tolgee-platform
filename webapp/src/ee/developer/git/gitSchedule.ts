import { components } from 'tg.service/apiSchema.generated';

export type GitPushSchedule =
  components['schemas']['GitRepositoryConnectionModel']['pushSchedule'];

export const GIT_SCHEDULES: GitPushSchedule[] = [
  'QUIET',
  'HOURLY',
  'DAILY',
  'MANUAL',
];
