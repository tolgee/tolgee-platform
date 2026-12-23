import React, { useMemo, useState } from 'react';
import { Box, styled, Typography } from '@mui/material';
import { T, useTranslate } from '@tolgee/react';
import { useResizeObserver } from 'usehooks-ts';
import { LINKS, PARAMS } from 'tg.constants/links';
import { useProject } from 'tg.hooks/useProject';
import { useGlobalContext } from 'tg.globalContext/GlobalContext';
import { useUrlSearchState } from 'tg.hooks/useUrlSearchState';
import { useApiInfiniteQuery } from 'tg.service/http/useQueryApi';
import { BaseProjectView } from 'tg.views/projects/BaseProjectView';
import { ProjectLanguagesProvider } from 'tg.hooks/ProjectLanguagesProvider';
import { BoxLoading } from 'tg.component/common/BoxLoading';
import { EmptyListMessage } from 'tg.component/common/EmptyListMessage';
import { useDateCounter } from 'tg.hooks/useDateCounter';
import { ActivityDateSeparator } from 'tg.views/projects/dashboard/ActivityDateSeparator';
import { ActivityLoader } from 'tg.views/projects/activityStream/ActivityLoader';
import { useActivityPages } from 'tg.views/projects/activityStream/useActivityPages';
import { LanguagesSelect } from 'tg.component/common/form/LanguagesSelect/LanguagesSelect';
import { ActivityRevisionRow } from 'tg.views/projects/activityStream/ActivityRevisionRow';
import { ActivitySelect } from 'tg.views/projects/activityStream/ActivitySelect';
import {
  renderListFilter,
  renderTreeFilter,
} from 'tg.views/projects/activityStream/ActivityFilterOptions';
import { ActivityRevisionChanges } from 'tg.component/activity/ActivityDetail/ActivityRevisionChanges';
import { useActivityFilter } from 'tg.views/projects/activityStream/useActivityFilter';
import { ActivityDateRangeFilter } from 'tg.views/projects/activityStream/ActivityDateRangeFilter';
import {
  decodeDateRange,
  encodeDateRange,
  resolveDateRange,
} from 'tg.fixtures/dateRange';
import { useBranchFromUrlPath } from 'tg.component/branching/useBranchFromUrlPath';

const StyledHeader = styled(Box)`
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: ${({ theme }) => theme.spacing(2)};
  position: sticky;
  z-index: 2;
  transition: top 0.2s;
  padding: ${({ theme }) => theme.spacing(1.5, 0, 1)};
  margin: ${({ theme }) => theme.spacing(-1.5, 0, 0)};
  background: ${({ theme }) => theme.palette.background.default};
`;

const StyledFilters = styled(Box)`
  display: flex;
  gap: ${({ theme }) => theme.spacing(1)};
  flex-wrap: wrap;
`;

const StyledList = styled(Box)`
  display: grid;
  grid-template-columns: fit-content(30%) 1fr auto;
  gap: 3px 0px;
`;

const StyledExpanded = styled(Box)`
  grid-column: 1 / span 3;
  margin: ${({ theme }) => theme.spacing(-0.5, 1.5, 1.5, 5.5)};
`;

export const ActivityStreamView = () => {
  const { t } = useTranslate();
  const project = useProject();
  const branch = useBranchFromUrlPath();
  const topBarHeight = useGlobalContext((c) => c.layout.topBarHeight);
  const [header, setHeader] = useState<HTMLDivElement | null>(null);
  const headerRef = useMemo(() => ({ current: header }), [header]);
  const { height: headerHeight = 0 } = useResizeObserver({
    ref: headerRef,
    box: 'border-box',
  });
  const [users, setUsers] = useUrlSearchState('user', {
    array: true,
    defaultVal: [],
  });
  const [activities, setActivities] = useUrlSearchState('type', {
    array: true,
    defaultVal: [],
  });
  const [languageTags, setLanguageTags] = useUrlSearchState('language', {
    array: true,
    defaultVal: [],
  });
  const [time, setTime] = useUrlSearchState('time', { defaultVal: 'ALL' });
  const [expanded, setExpanded] = useState<number>();

  const filter = useActivityFilter(
    {
      users: users as string[],
      activities: activities as string[],
      languages: languageTags as string[],
    },
    (f) => {
      setUsers(f.users);
      setActivities(f.activities);
      setLanguageTags(f.languages);
    },
    { enabled: true }
  );

  const dateRange = decodeDateRange(time as string | undefined);
  const { from, to } = resolveDateRange(dateRange);

  const path = { projectId: project.id };
  const query = {
    size: 30,
    branch,
    ...filter.query,
    filterFrom: from,
    filterTo: to,
  };

  const loadable = useApiInfiniteQuery({
    url: '/v2/projects/{projectId}/activity/stream',
    method: 'get',
    path,
    query,
    options: {
      enabled: filter.canLoad,
      keepPreviousData: true,
      getNextPageParam: (lastPage) => {
        const page = lastPage.page;
        if (page && page.number! + 1 < page.totalPages!) {
          return { path, query: { ...query, page: page.number! + 1 } };
        }
        return null;
      },
    },
  });

  const { items, isLoading, loaderRef } = useActivityPages(loadable, {
    empty: filter.nothingSelected || filter.languagesFailed,
    rootMargin: '200px',
  });
  const failed = loadable.isError || filter.languagesFailed;
  const counter = useDateCounter();

  return (
    <BaseProjectView
      windowTitle={t('activity_stream_title')}
      maxWidth="wide"
      branching
      navigation={[
        [
          t('activity_stream_title'),
          LINKS.PROJECT_ACTIVITY.build({ [PARAMS.PROJECT_ID]: project.id }),
        ],
      ]}
    >
      <ProjectLanguagesProvider>
        <StyledHeader ref={setHeader} sx={{ top: topBarHeight }}>
          <Typography variant="h4">
            <T keyName="activity_stream_title" />
          </Typography>
          <StyledFilters>
            {filter.users && (
              <ActivitySelect
                name={t('activity_filter_people')}
                value={filter.users.value}
                summary={filter.users.summary}
                menuSx={{ minWidth: 200, maxHeight: 420 }}
                data-cy="activity-stream-filter-user"
              >
                {renderListFilter(filter.users)}
              </ActivitySelect>
            )}
            <ActivitySelect
              name={t('activity_filter_events')}
              value={filter.activities.value}
              summary={filter.activities.summary}
              menuSx={{ minWidth: 280, maxWidth: 400, maxHeight: 480 }}
              data-cy="activity-stream-filter-activity"
            >
              {renderTreeFilter(filter.activities)}
            </ActivitySelect>
            <LanguagesSelect
              name={t('activity_filter_languages')}
              context="translations"
              allSelectedLabel={t('languages_permitted_list_select_all')}
              placeholder={t('activity_stream_no_languages')}
              {...filter.languages}
              enableEmpty
            />
            <ActivityDateRangeFilter
              value={dateRange}
              onChange={(value) => setTime(encodeDateRange(value))}
              since={filter.since}
            />
          </StyledFilters>
        </StyledHeader>
        {isLoading || filter.isLoading ? (
          <BoxLoading />
        ) : items.length === 0 && failed ? (
          <ActivityLoader
            isError
            onRetry={
              filter.languagesFailed
                ? filter.retryLanguages
                : () => loadable.refetch()
            }
          />
        ) : items.length === 0 ? (
          <EmptyListMessage>
            <T keyName="activity_stream_empty" />
          </EmptyListMessage>
        ) : (
          <StyledList data-cy="activity-stream-list">
            {items.map((item) => {
              const date = new Date(item.timestamp);
              const isExpanded = expanded === item.revisionId;
              return (
                <React.Fragment key={item.revisionId}>
                  {counter.isNewDate(date) && (
                    <ActivityDateSeparator
                      date={date}
                      stickyTop={topBarHeight + headerHeight}
                      background="default"
                    />
                  )}
                  <ActivityRevisionRow
                    data={item}
                    expanded={isExpanded}
                    onClick={() =>
                      setExpanded(isExpanded ? undefined : item.revisionId)
                    }
                  />
                  {isExpanded && (
                    <StyledExpanded>
                      <ActivityRevisionChanges
                        data={item}
                        diffEnabled
                        hideUser
                      />
                    </StyledExpanded>
                  )}
                </React.Fragment>
              );
            })}
            {loadable.hasNextPage && (
              <Box gridColumn="1 / span 3" ref={loaderRef}>
                <ActivityLoader
                  isError={loadable.isError}
                  onRetry={() => loadable.fetchNextPage()}
                />
              </Box>
            )}
          </StyledList>
        )}
      </ProjectLanguagesProvider>
    </BaseProjectView>
  );
};
