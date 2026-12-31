import { T } from '@tolgee/react';

import { GitPushSchedule } from 'tg.ee.module/developer/git/gitSchedule';

type Props = {
  schedule: GitPushSchedule;
};

export const GitScheduleLabel = ({ schedule }: Props) => {
  switch (schedule) {
    case 'QUIET':
      return <T keyName="git_schedule_quiet" />;
    case 'HOURLY':
      return <T keyName="git_schedule_hourly" />;
    case 'DAILY':
      return <T keyName="git_schedule_daily" />;
    case 'MANUAL':
      return <T keyName="git_schedule_manual" />;
  }
};
