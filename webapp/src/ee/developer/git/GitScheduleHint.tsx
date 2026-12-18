import { T } from '@tolgee/react';

import { GitPushSchedule } from 'tg.ee.module/developer/git/gitSchedule';

type Props = {
  schedule: GitPushSchedule;
};

export const GitScheduleHint = ({ schedule }: Props) => {
  switch (schedule) {
    case 'QUIET':
      return <T keyName="git_schedule_quiet_hint" />;
    case 'HOURLY':
      return <T keyName="git_schedule_hourly_hint" />;
    case 'DAILY':
      return <T keyName="git_schedule_daily_hint" />;
    case 'MANUAL':
      return <T keyName="git_schedule_manual_hint" />;
  }
};
