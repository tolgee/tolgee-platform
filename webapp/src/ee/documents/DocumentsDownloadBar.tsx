import { useState } from 'react';
import { MenuItem, Select, styled } from '@mui/material';
import { T, useTranslate } from '@tolgee/react';
import { Download01 } from '@untitled-ui/icons-react';

import LoadingButton from 'tg.component/common/form/LoadingButton';
import { LanguagesSelect } from 'tg.component/common/form/LanguagesSelect/LanguagesSelect';
import { components } from 'tg.service/apiSchema.generated';
import {
  DownloadFormat,
  useDocumentDownload,
} from 'tg.ee.module/documents/useDocumentDownload';

type LanguageModel = components['schemas']['LanguageModel'];

const StyledBar = styled('div')`
  position: sticky;
  bottom: ${({ theme }) => theme.spacing(2)};
  display: flex;
  gap: ${({ theme }) => theme.spacing(1.5)};
  align-items: center;
  width: fit-content;
  margin-top: ${({ theme }) => theme.spacing(2)};
  padding: ${({ theme }) => theme.spacing(1, 1.5, 1, 2.5)};
  border-radius: ${({ theme }) => theme.spacing(1)};
  background-color: ${({ theme }) =>
    theme.palette.mode === 'dark'
      ? theme.palette.emphasis[200]
      : theme.palette.emphasis[50]};
  box-shadow: 2px 2px 5px rgba(0, 0, 0, 0.25);
`;

type Props = {
  projectId: number;
  documentIds: number[];
  languages: LanguageModel[];
};

export const DocumentsDownloadBar = ({
  projectId,
  documentIds,
  languages,
}: Props) => {
  const { t } = useTranslate();
  const [languageTags, setLanguageTags] = useState(languages.map((l) => l.tag));
  const [format, setFormat] = useState<DownloadFormat>('DOCX');
  const { download, isLoading } = useDocumentDownload(projectId);

  return (
    <StyledBar data-cy="documents-download-bar">
      <span>
        <T
          keyName="documents_selected_count"
          params={{ count: documentIds.length }}
        />
      </span>
      <LanguagesSelect
        context="documents-download"
        languages={languages}
        value={languageTags}
        onChange={setLanguageTags}
        enableEmpty
        placeholder={t('batch_operations_select_languages_placeholder')}
        placement="top"
      />
      <Select
        size="small"
        value={format}
        onChange={(e) => setFormat(e.target.value as DownloadFormat)}
        sx={{ height: 40 }}
        data-cy="documents-download-format"
      >
        <MenuItem value="DOCX">DOCX</MenuItem>
        <MenuItem value="PDF">PDF</MenuItem>
        <MenuItem value="BOTH">{t('document_download_format_both')}</MenuItem>
      </Select>
      <LoadingButton
        variant="contained"
        color="primary"
        startIcon={<Download01 width={18} height={18} />}
        loading={isLoading}
        disabled={!languageTags.length}
        onClick={() =>
          download({
            documentIds,
            languageTags,
            format,
            zip: true,
          })
        }
        data-cy="documents-download-zip"
      >
        <T keyName="documents_download_zip" />
      </LoadingButton>
    </StyledBar>
  );
};
