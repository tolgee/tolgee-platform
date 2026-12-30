import { FunctionComponent } from 'react';
import { Box } from '@mui/material';
import { ActivityDetail } from 'tg.component/activity/ActivityDetail/ActivityDetail';
import { useProject } from 'tg.hooks/useProject';
import { ActivityUser } from 'tg.component/activity/ActivityUser';
import { ActivityModel } from 'tg.component/activity/types';
import {
  ActivityKeyCreatedChanges,
  fitsKeyCreatedTable,
} from 'tg.component/activity/ActivityDetail/ActivityKeyCreatedChanges';
import {
  ActivityTranslationChanges,
  fitsTranslationTable,
} from 'tg.component/activity/ActivityDetail/ActivityTranslationChanges';
import { hasAllEntities } from 'tg.component/activity/ActivityDetail/revisionEntities';

type Props = {
  data: ActivityModel;
  diffEnabled: boolean;
  hideUser?: boolean;
};

export const ActivityRevisionChanges: FunctionComponent<Props> = ({
  data,
  diffEnabled,
  hideUser,
}) => {
  const baseTag = useProject().baseLanguage?.tag;
  const entities = data.modifiedEntities ?? {};
  const list = Object.values(entities).flat();

  const user = !hideUser && (
    <Box display="flex">
      <ActivityUser item={data} />
    </Box>
  );

  if (hasAllEntities(data)) {
    if (data.type === 'CREATE_KEY' && fitsKeyCreatedTable(entities, baseTag)) {
      return (
        <>
          {user}
          <ActivityKeyCreatedChanges entities={entities} />
        </>
      );
    }
    if (fitsTranslationTable(list)) {
      return (
        <>
          {user}
          <ActivityTranslationChanges
            entities={list}
            showsSingleKey={Boolean(data.counts)}
            diffEnabled={diffEnabled}
          />
        </>
      );
    }
  }

  return (
    <ActivityDetail data={data} diffEnabled={diffEnabled} hideUser={hideUser} />
  );
};
