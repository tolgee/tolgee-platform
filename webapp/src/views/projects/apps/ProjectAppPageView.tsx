import React from 'react';
import {
  Box,
  Button,
  CircularProgress,
  styled,
  Typography,
} from '@mui/material';
import { T, useTranslate } from '@tolgee/react';
import { useParams } from 'react-router-dom';

import { BaseProjectView } from 'tg.views/projects/BaseProjectView';
import { LINKS, PARAMS } from 'tg.constants/links';
import { useApiQuery } from 'tg.service/http/useQueryApi';
import { useProject } from 'tg.hooks/useProject';
import { getDashboardPages } from 'tg.component/apps/appModules';
import { useAppIframe } from 'tg.views/projects/apps/useAppIframe';
import { useReportAppPageOpened } from 'tg.views/projects/apps/useReportAppPageOpened';

const LOADING_MIN_HEIGHT = 400;

// allow-same-origin is safe only while apps are served from a non-Tolgee origin.
const APP_IFRAME_SANDBOX =
  'allow-scripts allow-forms allow-same-origin allow-popups allow-popups-to-escape-sandbox allow-top-navigation-by-user-activation';

const StyledIframe = styled('iframe')`
  width: 100%;
  height: 100%;
  border: none;
  background: transparent;
  display: block;
`;

const StyledMessage = styled('div')`
  display: grid;
  gap: ${({ theme }) => theme.spacing(1)};
  justify-items: start;
  padding: ${({ theme }) => theme.spacing(3)};
  border: 1px dashed ${({ theme }) => theme.palette.divider};
  border-radius: ${({ theme }) => theme.shape.borderRadius}px;
`;

export const ProjectAppPageView = () => {
  const project = useProject();
  const { t } = useTranslate();
  const params = useParams<Record<string, string>>();
  const installId = Number(params[PARAMS.APP_INSTALL_ID]);
  const moduleKey = safeDecode(params[PARAMS.APP_MODULE_KEY]);

  const apps = useApiQuery({
    url: '/v2/projects/{projectId}/apps/enabled',
    method: 'get',
    path: { projectId: project.id },
  });

  const app = apps.data?._embedded?.projectApps?.find(
    (item) => item.id === installId
  );
  const page =
    app && getDashboardPages(app).find((p) => p.moduleKey === moduleKey);

  useReportAppPageOpened(page ? app : undefined, installId, moduleKey);

  const { iframeRef, iframeSrc, tokenFailed } = useAppIframe({
    installId,
    projectId: project.id,
    organizationId: project.organizationOwner?.id ?? null,
    baseUrl: app?.baseUrl ?? '',
    entry: page?.entry ?? '',
  });

  const title = page?.title ?? t('project_app_page_fallback_title', 'App');

  const loadingPlaceholder = (
    <Box
      display="flex"
      justifyContent="center"
      alignItems="center"
      minHeight={LOADING_MIN_HEIGHT}
      data-cy="project-app-page-loading"
    >
      <CircularProgress />
    </Box>
  );

  const getContent = () => {
    if (apps.isLoading) {
      return loadingPlaceholder;
    }

    if (apps.error) {
      return (
        <AppPageMessage
          dataCy="project-app-page-error"
          title={
            <T
              keyName="project_app_page_load_error"
              defaultValue="Failed to load this project's apps"
            />
          }
          description={
            <T
              keyName="project_app_page_load_error_description"
              defaultValue="Something went wrong while loading the apps enabled for this project. Try again."
            />
          }
          action={
            <Button
              data-cy="project-app-page-retry"
              variant="outlined"
              onClick={() => apps.refetch()}
            >
              <T keyName="project_app_page_retry" defaultValue="Retry" />
            </Button>
          }
        />
      );
    }

    if (!app || !page) {
      return (
        <AppPageMessage
          dataCy="project-app-page-missing"
          title={
            <T
              keyName="project_app_page_unknown"
              defaultValue="Unknown app page"
            />
          }
          description={
            <T
              keyName="project_app_page_unknown_description"
              defaultValue="This app is no longer enabled for this project, or the requested page doesn't exist."
            />
          }
        />
      );
    }

    if (tokenFailed) {
      return (
        <AppPageMessage
          dataCy="project-app-page-token-error"
          title={
            <T
              keyName="project_app_page_token_error"
              defaultValue="The app cannot be authorized"
            />
          }
          description={
            <T
              keyName="project_app_page_token_error_description"
              defaultValue="Tolgee couldn't issue a token for this app, so it cannot access your data. Reload the page to try again."
            />
          }
        />
      );
    }

    if (!iframeSrc) {
      return loadingPlaceholder;
    }

    return (
      <StyledIframe
        ref={iframeRef}
        data-cy="project-app-page-iframe"
        src={iframeSrc}
        sandbox={APP_IFRAME_SANDBOX}
        title={title}
      />
    );
  };

  return (
    <BaseProjectView
      maxWidth="max"
      stretch
      windowTitle={title}
      navigation={[
        [
          title,
          LINKS.PROJECT_APP_PAGE.build({
            [PARAMS.PROJECT_ID]: project.id,
            [PARAMS.APP_INSTALL_ID]: installId,
            [PARAMS.APP_MODULE_KEY]: encodeURIComponent(moduleKey),
          }),
        ],
      ]}
    >
      {getContent()}
    </BaseProjectView>
  );
};

const AppPageMessage = ({
  title,
  description,
  action,
  dataCy,
}: {
  title: React.ReactNode;
  description: React.ReactNode;
  action?: React.ReactNode;
  dataCy: string;
}) => (
  <StyledMessage data-cy={dataCy}>
    <Typography variant="h6">{title}</Typography>
    <Typography variant="body2" color="text.secondary">
      {description}
    </Typography>
    {action}
  </StyledMessage>
);

function safeDecode(value: string): string {
  try {
    return decodeURIComponent(value);
  } catch {
    return value;
  }
}
