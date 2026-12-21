import { QUERY } from 'tg.constants/links';
import { useUrlSearchState } from 'tg.hooks/useUrlSearchState';
import { components } from 'tg.service/apiSchema.generated';

type SummaryType = components['schemas']['NotificationModel']['type'];

export type PrefilterType = {
  activity?: number;
  failedJob?: number;
  task?: number;
  taskFilterNotDone?: boolean;
  notification?: number;
  summary?: { from: number; to: number; type: SummaryType };
  clear: () => void;
};

const stringToNumber = (input: string | undefined) => {
  const asNumber = Number(input);
  if (input !== undefined && !Number.isNaN(asNumber)) {
    return asNumber;
  }
  return undefined;
};

export const usePrefilter = (): PrefilterType | undefined => {
  const [activity, setActivity] = useUrlSearchState(
    QUERY.TRANSLATIONS_PREFILTERS_ACTIVITY,
    {
      defaultVal: undefined,
      history: true,
    }
  );
  const [failedJob, setFailedJob] = useUrlSearchState(
    QUERY.TRANSLATIONS_PREFILTERS_FAILED_JOB,
    {
      defaultVal: undefined,
      history: true,
    }
  );
  const [task, setTask] = useUrlSearchState(
    QUERY.TRANSLATIONS_PREFILTERS_TASK,
    {
      defaultVal: undefined,
      history: true,
    }
  );

  const [taskHideDone, setTaskHideDone] = useUrlSearchState(
    QUERY.TRANSLATIONS_PREFILTERS_TASK_HIDE_CLOSED,
    {
      defaultVal: undefined,
    }
  );

  const [notification, setNotification] = useUrlSearchState(
    QUERY.TRANSLATIONS_PREFILTERS_NOTIFICATION,
    {
      defaultVal: undefined,
      history: true,
    }
  );

  const [summaryFrom, setSummaryFrom] = useUrlSearchState(
    QUERY.TRANSLATIONS_PREFILTERS_SUMMARY_FROM,
    {
      defaultVal: undefined,
      history: true,
    }
  );

  const [summaryTo, setSummaryTo] = useUrlSearchState(
    QUERY.TRANSLATIONS_PREFILTERS_SUMMARY_TO,
    {
      defaultVal: undefined,
      history: true,
    }
  );

  const [summaryType, setSummaryType] = useUrlSearchState(
    QUERY.TRANSLATIONS_PREFILTERS_SUMMARY_TYPE,
    {
      defaultVal: undefined,
      history: true,
    }
  );

  const activityId = stringToNumber(activity);
  const failedJobId = stringToNumber(failedJob);
  const taskNumber = stringToNumber(task);
  const notificationId = stringToNumber(notification);
  const summaryFromTime = stringToNumber(summaryFrom);
  const summaryToTime = stringToNumber(summaryTo);

  function clear() {
    setActivity(undefined);
    setFailedJob(undefined);
    setTask(undefined);
    setTaskHideDone(undefined);
    setNotification(undefined);
    setSummaryFrom(undefined);
    setSummaryTo(undefined);
    setSummaryType(undefined);
  }

  if (activityId !== undefined) {
    return {
      activity: activityId,
      clear,
    };
  } else if (failedJobId !== undefined) {
    return {
      failedJob: failedJobId,
      clear,
    };
  } else if (taskNumber !== undefined) {
    return {
      task: taskNumber,
      taskFilterNotDone: taskHideDone === 'true',
      clear,
    };
  } else if (notificationId !== undefined) {
    return {
      notification: notificationId,
      clear,
    };
  } else if (summaryFromTime !== undefined && summaryToTime !== undefined) {
    return {
      summary: {
        from: summaryFromTime,
        to: summaryToTime,
        type: (summaryType as SummaryType | undefined) ?? 'NEW_KEYS',
      },
      clear,
    };
  }

  return undefined;
};
