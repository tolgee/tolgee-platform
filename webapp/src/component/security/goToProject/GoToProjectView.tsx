import React from 'react';
import { Redirect, useLocation } from 'react-router-dom';
import { Alert } from '@mui/material';
import { T, useTranslate } from '@tolgee/react';

import { LINKS } from 'tg.constants/links';
import { useApiQuery } from 'tg.service/http/useQueryApi';
import { DashboardPage } from 'tg.component/layout/DashboardPage';
import { CompactView } from 'tg.component/layout/CompactView';
import { FullPageLoading } from 'tg.component/common/FullPageLoading';

import { goToProjectTarget } from 'tg.component/security/goToProject/goToProjectTarget';
import { GoToProjectPicker } from 'tg.component/security/goToProject/GoToProjectPicker';

const GoToProjectView: React.FC = () => {
  const { t } = useTranslate();
  const { search } = useLocation();

  const projectsLoadable = useApiQuery({
    url: '/v2/projects',
    method: 'get',
    query: { size: 1, sort: ['name'] },
  });

  if (projectsLoadable.isError) {
    const title = t('go_to_project_title', 'Choose a project');
    return (
      <DashboardPage>
        <CompactView
          windowTitle={title}
          title={title}
          alerts={
            <Alert severity="error" data-cy="go-to-project-error">
              <T
                keyName="go_to_project_error"
                defaultValue="Could not load your projects."
              />
            </Alert>
          }
          primaryContent={null}
        />
      </DashboardPage>
    );
  }

  const data = projectsLoadable.data;
  if (!data) {
    return <FullPageLoading />;
  }

  const total = data.page?.totalElements ?? 0;
  const firstProject = data._embedded?.projects?.[0];

  if (total === 0 || !firstProject) {
    return <Redirect to={LINKS.PROJECT_ADD.build()} />;
  }

  if (total === 1) {
    return <Redirect to={goToProjectTarget(firstProject.id, search)} />;
  }

  return <GoToProjectPicker search={search} />;
};

export default GoToProjectView;
