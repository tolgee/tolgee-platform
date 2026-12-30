import React, { useState } from 'react';
import { Box, Button, styled, Typography } from '@mui/material';
import { T } from '@tolgee/react';
import { Link } from 'react-router-dom';
import { UseInfiniteQueryResult } from 'react-query';

import { BoxLoading } from 'tg.component/common/BoxLoading';
import { ActivityDateSeparator } from 'tg.views/projects/dashboard/ActivityDateSeparator';
import { useDateCounter } from 'tg.hooks/useDateCounter';
import { ActivityLoader } from 'tg.views/projects/activityStream/ActivityLoader';
import {
  ActivityPage,
  useActivityPages,
} from 'tg.views/projects/activityStream/useActivityPages';
import { ActivityDetailDialog } from 'tg.component/activity/ActivityDetail/ActivityDetailDialog';
import { ActivityModel } from 'tg.component/activity/types';
import { useUrlSearchState } from 'tg.hooks/useUrlSearchState';
import { EmptyListMessage } from 'tg.component/common/EmptyListMessage';
import { useBranchLinks } from 'tg.component/branching/useBranchLinks';
import { LINKS, PARAMS } from 'tg.constants/links';
import { useProject } from 'tg.hooks/useProject';
import { ActivityRevisionRow } from 'tg.views/projects/activityStream/ActivityRevisionRow';
import { ActivityMiniFilter } from 'tg.views/projects/activityStream/ActivityMiniFilter';
import {
  ActivityFilter,
  useActivityFilter,
} from 'tg.views/projects/activityStream/useActivityFilter';

const StyledContainer = styled('div')`
  position: absolute;
  inset: 0;
  display: flex;
  flex-direction: column;
  border: 1px solid ${({ theme }) => theme.palette.divider1};
  border-radius: 10px;
  overflow: hidden;
  background: ${({ theme }) => theme.palette.background.paper};
`;

const StyledHeader = styled('div')`
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: ${({ theme }) => theme.spacing(1.5, 1.5, 0, 2.5)};
`;

const StyledScroller = styled('div')`
  overflow-y: auto;
  overflow-x: hidden;
  flex: 1;
  min-height: 0;
  padding-left: ${({ theme }) => theme.spacing(1)};
`;

const StyledList = styled('div')`
  display: grid;
  grid-template-columns: fit-content(30%) 1fr auto;
  gap: 3px 0px;
  padding-bottom: 12px;
`;

const StyledLoadingWrapper = styled(Box)`
  grid-column: 1 / span 3;
  justify-self: center;
  margin-top: 5px;
`;

type Props = {
  activityLoadable: UseInfiniteQueryResult<ActivityPage>;
  filter: ActivityFilter;
  onFilterChange: (value: ActivityFilter) => void;
  filterState: ReturnType<typeof useActivityFilter>;
  onFilterOpen: () => void;
};

export const ActivityList: React.FC<React.PropsWithChildren<Props>> = ({
  activityLoadable,
  filter,
  onFilterChange,
  filterState,
  onFilterOpen,
}) => {
  const project = useProject();
  const { withBranchLink } = useBranchLinks();
  const [detailData, setDetailData] = useState<ActivityModel>();
  const [detailId, setDetailId] = useUrlSearchState('activity');

  const pages = useActivityPages(activityLoadable, {
    empty: filterState.nothingSelected || filterState.languagesFailed,
    rootMargin: '100px',
  });
  const { items, loaderRef } = pages;
  const isLoading = pages.isLoading || filterState.isLoading;
  const failed = activityLoadable.isError || filterState.languagesFailed;
  const counter = useDateCounter();

  return (
    <StyledContainer>
      <StyledHeader>
        <Typography variant="h4">
          <T keyName="dashboard_activity_title" />
        </Typography>
        <Box display="flex" alignItems="center" gap={2}>
          <Button
            size="small"
            component={Link}
            to={withBranchLink(LINKS.PROJECT_ACTIVITY, {
              [PARAMS.PROJECT_ID]: project.id,
            })}
            data-cy="dashboard-activity-stream-link"
          >
            <T keyName="dashboard_activity_stream_link" />
          </Button>
          <ActivityMiniFilter
            value={filter}
            onChange={onFilterChange}
            filterState={filterState}
            onOpen={onFilterOpen}
          />
        </Box>
      </StyledHeader>
      <StyledScroller>
        {isLoading && <BoxLoading />}
        {!isLoading && items.length === 0 && failed && (
          <ActivityLoader
            isError
            onRetry={
              filterState.languagesFailed
                ? filterState.retryLanguages
                : () => activityLoadable.refetch()
            }
          />
        )}
        {!isLoading &&
          items.length === 0 &&
          !failed &&
          filterState.isActive && (
            <EmptyListMessage>
              <T keyName="activity_stream_empty" />
            </EmptyListMessage>
          )}
        <StyledList>
          {items.map((item) => {
            const date = new Date(item.timestamp);
            return (
              <React.Fragment key={item.revisionId}>
                {counter.isNewDate(date) && (
                  <ActivityDateSeparator date={date} />
                )}
                <ActivityRevisionRow
                  data={item}
                  opensDialog
                  onClick={() => {
                    setDetailData(item);
                    setDetailId(String(item.revisionId));
                  }}
                />
              </React.Fragment>
            );
          })}
          {items.length > 0 && activityLoadable.hasNextPage && (
            <StyledLoadingWrapper ref={loaderRef}>
              <ActivityLoader
                isError={activityLoadable.isError}
                onRetry={() => activityLoadable.fetchNextPage()}
              />
            </StyledLoadingWrapper>
          )}
        </StyledList>
      </StyledScroller>
      {detailId && (
        <ActivityDetailDialog
          data={detailData}
          detailId={Number(detailId)}
          initialDiffEnabled
          open={Boolean(detailId)}
          onClose={() => {
            setDetailData(undefined);
            setDetailId(undefined);
          }}
          maxWidth="lg"
        />
      )}
    </StyledContainer>
  );
};
