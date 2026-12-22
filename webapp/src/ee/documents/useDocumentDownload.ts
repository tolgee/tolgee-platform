import { useApiMutation } from 'tg.service/http/useQueryApi';
import { downloadResponseAsFile } from 'tg.fixtures/downloadResponseAsFile';

export type DownloadFormat = 'DOCX' | 'PDF' | 'BOTH';

type DownloadParams = {
  documentIds?: number[];
  languageTags: string[];
  format: DownloadFormat;
  zip?: boolean;
};

export const useDocumentDownload = (projectId: number) => {
  const singleLoadable = useApiMutation({
    url: '/v2/projects/{projectId}/documents/{documentId}/export',
    method: 'get',
    fetchOptions: { rawResponse: true },
  });

  const zipLoadable = useApiMutation({
    url: '/v2/projects/{projectId}/documents/export-zip',
    method: 'get',
    fetchOptions: { rawResponse: true },
  });

  const onSuccess = (fallbackName: string) => (response: unknown) =>
    downloadResponseAsFile(response as Response, fallbackName);

  const download = ({
    documentIds,
    languageTags,
    format,
    zip,
  }: DownloadParams) => {
    const formats: ('DOCX' | 'PDF')[] =
      format === 'BOTH' ? ['DOCX', 'PDF'] : [format];
    if (
      !zip &&
      documentIds?.length === 1 &&
      languageTags.length === 1 &&
      formats.length === 1
    ) {
      singleLoadable.mutate(
        {
          path: { projectId, documentId: documentIds[0] },
          query: { languageTag: languageTags[0], format: formats[0] },
        },
        { onSuccess: onSuccess(`document.${formats[0].toLowerCase()}`) }
      );
      return;
    }
    zipLoadable.mutate(
      {
        path: { projectId },
        query: { documentIds, languageTags, formats },
      },
      { onSuccess: onSuccess('documents.zip') }
    );
  };

  return {
    download,
    isLoading: singleLoadable.isLoading || zipLoadable.isLoading,
  };
};
