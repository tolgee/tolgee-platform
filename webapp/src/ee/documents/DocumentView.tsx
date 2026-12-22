import { useRouteMatch } from 'react-router-dom';
import { PARAMS } from 'tg.constants/links';
import { useProject } from 'tg.hooks/useProject';
import { useApiQuery } from 'tg.service/http/useQueryApi';
import { BaseProjectView } from 'tg.views/projects/BaseProjectView';
import { TranslationsContextProvider } from 'tg.views/projects/translations/context/TranslationsContext';
import { HeaderNsContext } from 'tg.views/projects/translations/context/HeaderNsContext';
import { useAiReviewFeatureEnabled, useQaChecksEnabled } from 'tg.ee';
import { HideObserver } from 'tg.component/layout/TopBar/HideObserver';
import { DocumentContent } from 'tg.ee.module/documents/DocumentContent';

export const DocumentView = () => {
  const project = useProject();
  const match = useRouteMatch();
  const documentId = Number(match.params[PARAMS.DOCUMENT_ID]);
  const qaChecksEnabled = useQaChecksEnabled();
  const aiReviewFeatureEnabled = useAiReviewFeatureEnabled();

  const documentLoadable = useApiQuery({
    url: '/v2/projects/{projectId}/documents/{documentId}',
    method: 'get',
    path: { projectId: project.id, documentId },
  });

  if (!documentLoadable.data) {
    return (
      <BaseProjectView windowTitle="" loading={documentLoadable.isLoading}>
        {null}
      </BaseProjectView>
    );
  }

  return (
    <TranslationsContextProvider
      projectId={project.id}
      baseLang={project.baseLanguage?.tag}
      updateLocalStorageLanguages
      aiPlayground={false}
      qaChecksEnabled={qaChecksEnabled}
      aiReviewFeatureEnabled={aiReviewFeatureEnabled}
      documentId={documentId}
    >
      <HideObserver />
      <HeaderNsContext>
        <DocumentContent document={documentLoadable.data} />
      </HeaderNsContext>
    </TranslationsContextProvider>
  );
};
