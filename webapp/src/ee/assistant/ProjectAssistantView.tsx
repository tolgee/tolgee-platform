import { useTranslate } from '@tolgee/react';
import { Redirect } from 'react-router-dom';

import { LINKS, PARAMS } from 'tg.constants/links';
import { useProject } from 'tg.hooks/useProject';
import { BaseProjectView } from 'tg.views/projects/BaseProjectView';

import { AssistantChat } from 'tg.ee.module/assistant/AssistantChat';
import { useAssistantInfo } from 'tg.ee.module/assistant/useAssistantInfo';

export const ProjectAssistantView = () => {
  const { t } = useTranslate();
  const project = useProject();
  const organizationId = project.organizationOwner?.id;
  const info = useAssistantInfo(organizationId);

  if (!info.isLoading && !info.data?.enabled) {
    return (
      <Redirect
        to={LINKS.PROJECT_DASHBOARD.build({ [PARAMS.PROJECT_ID]: project.id })}
      />
    );
  }

  return (
    <BaseProjectView
      windowTitle={t('assistant_title', 'AI assistant')}
      loading={info.isLoading}
      maxWidth="max"
      navigation={[
        [
          t('assistant_title', 'AI assistant'),
          LINKS.PROJECT_ASSISTANT.build({ [PARAMS.PROJECT_ID]: project.id }),
        ],
      ]}
    >
      {info.data && organizationId !== undefined && (
        <AssistantChat
          key={project.id}
          organizationId={organizationId}
          info={info.data}
          projectId={project.id}
        />
      )}
    </BaseProjectView>
  );
};
