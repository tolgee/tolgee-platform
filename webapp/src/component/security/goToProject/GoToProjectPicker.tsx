import React, { useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Alert,
  Box,
  Button,
  styled,
  TextField,
  Typography,
} from '@mui/material';
import { T, useTranslate } from '@tolgee/react';
import { useDebounce } from 'use-debounce';

import { useApiInfiniteQuery } from 'tg.service/http/useQueryApi';
import { DashboardPage } from 'tg.component/layout/DashboardPage';
import { CompactView } from 'tg.component/layout/CompactView';
import { AvatarImg } from 'tg.component/common/avatar/AvatarImg';
import { SmoothProgress } from 'tg.component/SmoothProgress';

import { goToProjectTarget } from 'tg.component/security/goToProject/goToProjectTarget';

const StyledRow = styled(Link)`
  display: grid;
  grid-template-columns: auto 1fr;
  gap: ${({ theme }) => theme.spacing(1.5)};
  align-items: center;
  padding: ${({ theme }) => theme.spacing(1, 1.5)};
  border-radius: ${({ theme }) => theme.shape.borderRadius}px;
  color: inherit;
  text-decoration: none;

  &:hover,
  &:focus-visible {
    background: ${({ theme }) => theme.palette.action.hover};
  }
`;

const StyledOrganization = styled(Typography)`
  color: ${({ theme }) => theme.palette.text.secondary};
`;

type Props = {
  search: string;
};

export const GoToProjectPicker: React.FC<Props> = ({ search }) => {
  const { t } = useTranslate();
  const [inputValue, setInputValue] = useState('');
  const [searchText] = useDebounce(inputValue, 500);

  const query = {
    params: { search: searchText || undefined },
    size: 20,
    sort: ['name', 'id'],
  };

  const projectsLoadable = useApiInfiniteQuery({
    url: '/v2/projects',
    method: 'get',
    query,
    options: {
      keepPreviousData: true,
      getNextPageParam: (lastPage) => {
        if (
          lastPage.page &&
          lastPage.page.number! < lastPage.page.totalPages! - 1
        ) {
          return {
            query: {
              ...query,
              page: lastPage.page.number! + 1,
            },
          };
        }
        return null;
      },
    },
  });

  const loadedPages = projectsLoadable.data?.pages;
  const projects =
    loadedPages?.flatMap((page) => page._embedded?.projects ?? []) ?? [];

  const title = t('go_to_project_title', 'Choose a project');

  return (
    <DashboardPage>
      <CompactView
        windowTitle={title}
        title={title}
        subtitle={
          <T
            keyName="go_to_project_subtitle"
            defaultValue="You have more than one project. Pick the one you want to open."
          />
        }
        primaryContent={
          <Box data-cy="go-to-project-picker">
            <TextField
              data-cy="go-to-project-search"
              fullWidth
              size="small"
              autoFocus
              value={inputValue}
              onChange={(e) => setInputValue(e.target.value)}
              placeholder={t(
                'go_to_project_search_placeholder',
                'Search projects or organizations'
              )}
            />
            <SmoothProgress loading={projectsLoadable.isFetching} />
            <Box display="grid" mt={1}>
              {projects.map((project) => (
                <StyledRow
                  key={project.id}
                  to={goToProjectTarget(project.id, search)}
                  data-cy="go-to-project-item"
                  data-cy-name={project.name}
                >
                  <AvatarImg
                    owner={{
                      name: project.name,
                      avatar: project.avatar,
                      type: 'PROJECT',
                      id: project.id,
                    }}
                    size={32}
                  />
                  <Box>
                    <Typography variant="body1">{project.name}</Typography>
                    <StyledOrganization variant="body2">
                      {project.organizationOwner?.name}
                    </StyledOrganization>
                  </Box>
                </StyledRow>
              ))}
            </Box>
            {projectsLoadable.isError && (
              <Alert
                severity="error"
                data-cy="go-to-project-list-error"
                sx={{ mt: 2 }}
                action={
                  <Button
                    color="inherit"
                    size="small"
                    data-cy="go-to-project-retry"
                    onClick={() => projectsLoadable.refetch()}
                  >
                    <T keyName="global_retry_button" />
                  </Button>
                }
              >
                <T
                  keyName="go_to_project_error"
                  defaultValue="Could not load your projects."
                />
              </Alert>
            )}
            {!projectsLoadable.isError &&
              loadedPages &&
              projects.length === 0 && (
                <Typography
                  data-cy="go-to-project-empty"
                  color="text.secondary"
                  mt={2}
                >
                  <T keyName="global_nothing_found" />
                </Typography>
              )}
            {projectsLoadable.hasNextPage && (
              <Box display="flex" justifyContent="center" mt={1}>
                <Button
                  data-cy="go-to-project-load-more"
                  disabled={projectsLoadable.isFetchingNextPage}
                  onClick={() => projectsLoadable.fetchNextPage()}
                >
                  <T keyName="global_load_more" />
                </Button>
              </Box>
            )}
          </Box>
        }
      />
    </DashboardPage>
  );
};
