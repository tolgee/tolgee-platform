import { Typography } from '@mui/material';
import { useTranslate } from '@tolgee/react';

import { useProject } from 'tg.hooks/useProject';
import { useProjectLanguages } from 'tg.hooks/useProjectLanguages';
import { ProjectLanguagesProvider } from 'tg.hooks/ProjectLanguagesProvider';
import { useApiMutation } from 'tg.service/http/useQueryApi';
import {
  AutoTranslateValue,
  DocumentAutoTranslateFields,
} from './DocumentAutoTranslateFields';
import { useDocumentSettings } from './useDocumentSettings';

const DocumentSettingsFields = () => {
  const { t } = useTranslate();
  const project = useProject();
  const allIds = useProjectLanguages()
    .filter((l) => !l.base)
    .map((l) => l.id);
  const { value } = useDocumentSettings(project.id);

  const updateMutation = useApiMutation({
    url: '/v2/projects/{projectId}/documents/settings',
    method: 'put',
    invalidatePrefix: '/v2/projects/{projectId}/documents/settings',
  });

  if (!value) {
    return null;
  }

  const save = ({ enabled, languageIds }: AutoTranslateValue) =>
    updateMutation.mutate({
      path: { projectId: project.id },
      content: {
        'application/json': {
          autoTranslate: enabled,
          autoTranslateLanguageIds: allIds.every((id) =>
            languageIds.includes(id)
          )
            ? undefined
            : languageIds,
        },
      },
    });

  return (
    <>
      <Typography variant="h5" mt={5} mb="20px">
        {t('documents_title')}
      </Typography>
      <DocumentAutoTranslateFields
        value={value}
        onChange={save}
        disabled={updateMutation.isLoading}
      />
    </>
  );
};

export const DocumentSettings = () => {
  const project = useProject();
  if (project.type !== 'DOCUMENTS') {
    return null;
  }
  return (
    <ProjectLanguagesProvider>
      <DocumentSettingsFields />
    </ProjectLanguagesProvider>
  );
};
