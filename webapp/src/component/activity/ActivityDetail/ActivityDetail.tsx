import { useEffect, useMemo } from 'react';
import { Box, styled } from '@mui/material';
import { useInView } from 'react-intersection-observer';
import { ActivityUser } from 'tg.component/activity/ActivityUser';
import { buildActivity } from 'tg.component/activity/activityTools';
import { ActivityModel } from 'tg.component/activity/types';
import { ActivityEntities } from 'tg.component/activity/ActivityDetail/ActivityEntities';
import {
  ActivityTranslationChanges,
  fitsTranslationTable,
} from 'tg.component/activity/ActivityDetail/ActivityTranslationChanges';
import { useRevisionEntities } from 'tg.component/activity/ActivityDetail/useRevisionEntities';
import {
  groupByClass,
  hasAllEntities,
  splitForTable,
} from 'tg.component/activity/ActivityDetail/revisionEntities';
import { ActivityLoader } from 'tg.views/projects/activityStream/ActivityLoader';

const StyledContainer = styled('div')`
  display: grid;
  gap: ${({ theme }) => theme.spacing(1)};
  & > * {
    min-width: 0;
  }
`;

type Props = {
  data: ActivityModel;
  diffEnabled: boolean;
  hideUser?: boolean;
};

export const ActivityDetail = ({ data, diffEnabled, hideUser }: Props) => {
  const { ref, inView } = useInView({ rootMargin: '200px' });
  const loadsEntities = !hasAllEntities(data);
  const loaded = useRevisionEntities(data, loadsEntities);
  const loadedCount = loaded.entities.length;

  useEffect(() => {
    if (inView && !loaded.isError) loaded.loadMore();
  }, [inView, loadedCount, loaded.isError]);

  const { inTable, createdKeyIds, activity } = useMemo(() => {
    const entities = loadsEntities
      ? loaded.entities
      : Object.values(data.modifiedEntities ?? {}).flat();
    const { inTable, createdKeyIds, rest } = splitForTable(entities, (e) =>
      fitsTranslationTable([e])
    );
    const activity = buildActivity({
      ...data,
      modifiedEntities: groupByClass(rest),
    });
    return {
      inTable,
      createdKeyIds,
      activity: loadsEntities
        ? {
            ...activity,
            entities: activity.entities.filter((e) => e.type !== 'Params'),
          }
        : activity,
    };
  }, [data, loadsEntities, loadedCount]);
  const description = activity.options?.description?.(data);

  return (
    <StyledContainer data-cy="activity-detail">
      {!hideUser && (
        <Box display="flex">
          <ActivityUser item={data} />
        </Box>
      )}
      {description && <Box ml={1}>{description}</Box>}
      {inTable.length > 0 && (
        <ActivityTranslationChanges
          entities={inTable}
          createdKeyIds={createdKeyIds}
          showsSingleKey
          diffEnabled={diffEnabled}
        />
      )}
      <ActivityEntities
        activity={activity}
        diffEnabled={diffEnabled}
        showAllReferences={loadsEntities || activity.entities.length > 1}
      />
      {loadsEntities && (loaded.hasMore || loaded.isError) && (
        <div ref={ref}>
          <ActivityLoader isError={loaded.isError} onRetry={loaded.loadMore} />
        </div>
      )}
    </StyledContainer>
  );
};
