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
      return <T keyName="git_schedule_quiet" defaultValue="Continuously" />;
    case 'HOURLY':
      return (
        <T keyName="git_schedule_hourly" defaultValue="At most once an hour" />
      );
    case 'DAILY':
      return (
        <T keyName="git_schedule_daily" defaultValue="At most once a day" />
      );
    case 'MANUAL':
      return <T keyName="git_schedule_manual" defaultValue="Only manually" />;
  }
};

export const GitScheduleHint = ({ schedule }: Props) => {
  switch (schedule) {
    case 'QUIET':
      return (
        <T
          keyName="git_schedule_quiet_hint"
          defaultValue="Soon after translations change."
        />
      );
    case 'HOURLY':
      return (
        <T
          keyName="git_schedule_hourly_hint"
          defaultValue="All changes of an hour in one push."
        />
      );
    case 'DAILY':
      return (
        <T
          keyName="git_schedule_daily_hint"
          defaultValue="All changes of a day in one push."
        />
      );
    case 'MANUAL':
      return (
        <T
          keyName="git_schedule_manual_hint"
          defaultValue="Only when someone clicks Push now."
        />
      );
  }
};

const BadgeLabel = ({ schedule }: Props) => {
  switch (schedule) {
    case 'QUIET':
      return (
        <T keyName="git_schedule_badge_quiet" defaultValue="Auto-push on" />
      );
    case 'HOURLY':
      return (
        <T
          keyName="git_schedule_badge_hourly"
          defaultValue="Auto-push hourly"
        />
      );
    case 'DAILY':
      return (
        <T keyName="git_schedule_badge_daily" defaultValue="Auto-push daily" />
      );
    case 'MANUAL':
      return (
        <T keyName="git_schedule_badge_manual" defaultValue="Auto-push off" />
      );
  }
};

const BadgeTip = ({ schedule }: Props) => {
  switch (schedule) {
    case 'QUIET':
      return (
        <T
          keyName="git_schedule_tip_quiet"
          defaultValue="Changes are pushed automatically, about 15 minutes after the last translation update."
        />
      );
    case 'HOURLY':
      return (
        <T
          keyName="git_schedule_tip_hourly"
          defaultValue="Changes are pushed automatically, at most once an hour."
        />
      );
    case 'DAILY':
      return (
        <T
          keyName="git_schedule_tip_daily"
          defaultValue="Changes are pushed automatically, at most once a day."
        />
      );
    case 'MANUAL':
      return (
        <T
          keyName="git_schedule_tip_manual"
          defaultValue="Changes are pushed only when someone clicks Push now."
        />
      );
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
