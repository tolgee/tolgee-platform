import { useState } from 'react';
import { ListSubheader, Menu, MenuItem } from '@mui/material';
import { Download01 } from '@untitled-ui/icons-react';
import { T } from '@tolgee/react';

import { useApiMutation } from 'tg.service/http/useQueryApi';
import { downloadResponseAsFile } from 'tg.fixtures/downloadResponseAsFile';
import { useProjectLanguages } from 'tg.hooks/useProjectLanguages';
import LoadingButton from 'tg.component/common/form/LoadingButton';
import { components } from 'tg.service/apiSchema.generated';

type DocumentModel = components['schemas']['DocumentModel'];

const FORMATS = ['DOCX', 'PDF'] as const;

type Props = {
  projectId: number;
  document: DocumentModel;
  variant?: 'text' | 'contained';
};

export const DocumentExportMenu = ({ projectId, document, variant }: Props) => {
  const [anchorEl, setAnchorEl] = useState<HTMLElement | null>(null);
  const languages = useProjectLanguages()
    .slice()
    .sort((a, b) => Number(b.base) - Number(a.base));

  const exportLoadable = useApiMutation({
    url: '/v2/projects/{projectId}/documents/{documentId}/export',
    method: 'get',
    fetchOptions: { rawResponse: true },
  });

  const handleExport = (
    languageTag: string,
    format: (typeof FORMATS)[number]
  ) => {
    setAnchorEl(null);
    exportLoadable.mutate(
      {
        path: { projectId, documentId: document.id },
        query: { languageTag, format },
      },
      {
        onSuccess(response) {
          return downloadResponseAsFile(
            response as unknown as Response,
            `${document.name}_${languageTag}.${format.toLowerCase()}`
          );
        },
      }
    );
  };

  return (
    <>
      <LoadingButton
        size="small"
        variant={variant ?? 'text'}
        color="primary"
        startIcon={<Download01 width={18} height={18} />}
        loading={exportLoadable.isLoading}
        onClick={(e) => setAnchorEl(e.currentTarget)}
        data-cy="document-download-button"
      >
        <T keyName="document_download" />
      </LoadingButton>
      <Menu
        anchorEl={anchorEl}
        open={Boolean(anchorEl)}
        onClose={() => setAnchorEl(null)}
      >
        {languages.flatMap((language) => [
          <ListSubheader key={language.tag} sx={{ lineHeight: '32px' }}>
            {language.name}
          </ListSubheader>,
          ...FORMATS.map((format) => (
            <MenuItem
              key={`${language.tag}-${format}`}
              onClick={() => handleExport(language.tag, format)}
              data-cy="document-download-item"
              data-cy-language={language.tag}
              data-cy-format={format}
            >
              {format === 'DOCX' ? (
                <T keyName="document_download_docx" />
              ) : (
                <T keyName="document_download_pdf" />
              )}
            </MenuItem>
          )),
        ])}
      </Menu>
    </>
  );
};
