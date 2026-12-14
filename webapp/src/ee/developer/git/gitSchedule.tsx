import { Tooltip } from '@mui/material';
import { T } from '@tolgee/react';
import { Zap } from '@untitled-ui/icons-react';

import { StatusBadge } from 'tg.component/common/StatusBadge';
import { components } from 'tg.service/apiSchema.generated';

export type GitPushSchedule =
  components['schemas']['GitRepositoryConnectionModel']['pushSchedule'];

export const GIT_SCHEDULES: GitPushSchedule[] = [
  'QUIET',
  'HOURLY',
  'DAILY',
  'MANUAL',
];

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

const BadgeLabel = ({ schedule }: Props) => {
  switch (schedule) {
    case 'QUIET':
      return <T keyName="git_schedule_badge_quiet" />;
    case 'HOURLY':
      return <T keyName="git_schedule_badge_hourly" />;
    case 'DAILY':
      return <T keyName="git_schedule_badge_daily" />;
    case 'MANUAL':
      return <T keyName="git_schedule_badge_manual" />;
  }
};

const BadgeTip = ({ schedule }: Props) => {
  switch (schedule) {
    case 'QUIET':
      return <T keyName="git_schedule_tip_quiet" />;
    case 'HOURLY':
      return <T keyName="git_schedule_tip_hourly" />;
    case 'DAILY':
      return <T keyName="git_schedule_tip_daily" />;
    case 'MANUAL':
      return <T keyName="git_schedule_tip_manual" />;
  }
};

export const GitScheduleBadge = ({ schedule }: Props) => (
  <Tooltip title={<BadgeTip schedule={schedule} />}>
    <StatusBadge
      tone={schedule === 'MANUAL' ? 'neutral' : 'teal'}
      icon={<Zap />}
      data-cy="git-schedule-badge"
      data-cy-schedule={schedule}
    >
      <BadgeLabel schedule={schedule} />
    </StatusBadge>
  </Tooltip>
);
