import { useProjectLanguages } from 'tg.hooks/useProjectLanguages';
import { useApiQuery } from 'tg.service/http/useQueryApi';
import { AutoTranslateValue } from 'tg.ee.module/documents/DocumentAutoTranslateFields';

export const useDocumentSettings = (projectId: number) => {
  const languages = useProjectLanguages().filter((l) => !l.base);
  const settings = useApiQuery({
    url: '/v2/projects/{projectId}/documents/settings',
    method: 'get',
    path: { projectId },
  });
  const data = settings.data;
  const value: AutoTranslateValue | undefined = data && {
    enabled: data.autoTranslate,
    languageIds: languages
      .map((l) => l.id)
      .filter(
        (id) =>
          !data.autoTranslateLanguageIds ||
          data.autoTranslateLanguageIds.includes(id)
      ),
  };
  return { value, isLoading: settings.isLoading };
};
