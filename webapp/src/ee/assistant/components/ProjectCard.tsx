import { Box, Button, Skeleton, Typography } from '@mui/material';
import { Link } from 'react-router-dom';
import { useTranslate } from '@tolgee/react';

import { LINKS, PARAMS } from 'tg.constants/links';
import { useApiQuery } from 'tg.service/http/useQueryApi';
import { AvatarImg } from 'tg.component/common/avatar/AvatarImg';
import { CircledLanguageIconList } from 'tg.component/languages/CircledLanguageIconList';

import { AssistantCard } from 'tg.ee.module/assistant/components/AssistantCard';

export const ProjectCard = ({ projectId }: { projectId: number }) => {
  const { t } = useTranslate();
  const options = { retry: false, onError: () => undefined };
  const project = useApiQuery({
    url: '/v2/projects/{projectId}',
    method: 'get',
    path: { projectId },
    options,
  });
  const languages = useApiQuery({
    url: '/v2/projects/{projectId}/languages',
    method: 'get',
    path: { projectId },
    query: { size: 1000 },
    options,
  });

  if (project.isError) {
    return null;
  }

  return (
    <AssistantCard
      data-cy="assistant-project-card"
      sx={{
        px: 1.5,
        py: 1,
        display: 'flex',
        alignItems: 'center',
        gap: 1.25,
        flexWrap: 'wrap',
      }}
    >
      {!project.data ? (
        <>
          <Skeleton variant="rounded" width={32} height={32} />
          <Skeleton width={160} />
        </>
      ) : (
        <>
          <AvatarImg
            owner={{
              name: project.data.name,
              avatar: project.data.avatar,
              type: 'PROJECT',
              id: project.data.id,
            }}
            size={32}
          />
          <Box flexGrow={1} minWidth={0}>
            <Typography fontSize={15} noWrap>
              {project.data.name}
            </Typography>
            <Box display="flex" gap={0.5} flexWrap="wrap" mt={0.25}>
              <CircledLanguageIconList
                languages={languages.data?._embedded?.languages ?? []}
              />
            </Box>
          </Box>
          <Button
            size="small"
            variant="outlined"
            component={Link}
            to={LINKS.PROJECT_DASHBOARD.build({
              [PARAMS.PROJECT_ID]: projectId,
            })}
            data-cy="assistant-project-card-open"
          >
            {t('assistant_project_card_open', 'Open project')}
          </Button>
        </>
      )}
    </AssistantCard>
  );
};
