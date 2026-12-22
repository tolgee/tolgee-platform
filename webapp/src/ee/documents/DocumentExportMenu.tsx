import { useState } from 'react';
import {
  Divider,
  ListItemText,
  ListSubheader,
  Menu,
  MenuItem,
  ToggleButton,
  ToggleButtonGroup,
} from '@mui/material';
import { Download01 } from '@untitled-ui/icons-react';
import { T } from '@tolgee/react';

import { useProjectLanguages } from 'tg.hooks/useProjectLanguages';
import { useProjectPermissions } from 'tg.hooks/useProjectPermissions';
import LoadingButton from 'tg.component/common/form/LoadingButton';
import { components } from 'tg.service/apiSchema.generated';
import {
  DownloadFormat,
  useDocumentDownload,
} from 'tg.ee.module/documents/useDocumentDownload';

type DocumentModel = components['schemas']['DocumentModel'];

type Props = {
  projectId: number;
  document: DocumentModel;
  selectedLanguages?: string[];
  variant?: 'text' | 'contained';
};

const translatedPercent = (document: DocumentModel, languageTag: string) => {
  const counts = document.stateCounts[languageTag] ?? {};
  const done = (counts['TRANSLATED'] ?? 0) + (counts['REVIEWED'] ?? 0);
  return Math.round((done / (document.segmentCount || 1)) * 100);
};

export const DocumentExportMenu = ({
  projectId,
  document,
  selectedLanguages,
  variant,
}: Props) => {
  const [anchorEl, setAnchorEl] = useState<HTMLElement | null>(null);
  const [format, setFormat] = useState<DownloadFormat>('DOCX');
  const { satisfiesLanguageAccess } = useProjectPermissions();
  const languages = useProjectLanguages()
    .filter((l) => satisfiesLanguageAccess('translations.view', l.id))
    .sort((a, b) => Number(b.base) - Number(a.base));
  const { download, isLoading } = useDocumentDownload(projectId);

  const handleDownload = (languageTags: string[]) => {
    setAnchorEl(null);
    download({ documentIds: [document.id], languageTags, format });
  };

  return (
    <>
      <LoadingButton
        size="small"
        variant={variant ?? 'text'}
        color="primary"
        startIcon={<Download01 width={18} height={18} />}
        loading={isLoading}
        onClick={(e) => setAnchorEl(e.currentTarget)}
        data-cy="document-download-button"
      >
        <T keyName="document_download" />
      </LoadingButton>
      <Menu
        anchorEl={anchorEl}
        open={Boolean(anchorEl)}
        onClose={() => setAnchorEl(null)}
        MenuListProps={{ sx: { minWidth: 280 } }}
      >
        <ListSubheader sx={{ lineHeight: '32px' }}>
          <T keyName="export_translations_format_label" />
        </ListSubheader>
        <ToggleButtonGroup
          size="small"
          exclusive
          fullWidth
          value={format}
          onChange={(_, value) => value && setFormat(value)}
          sx={{ px: 2, pb: 1 }}
          data-cy="document-download-format"
        >
          <ToggleButton value="DOCX" data-cy="document-download-format-docx">
            DOCX
          </ToggleButton>
          <ToggleButton value="PDF" data-cy="document-download-format-pdf">
            PDF
          </ToggleButton>
          <ToggleButton value="BOTH" data-cy="document-download-format-both">
            <T keyName="document_download_format_both" />
          </ToggleButton>
        </ToggleButtonGroup>
        <Divider />
        {selectedLanguages?.length ? (
          <MenuItem
            onClick={() => handleDownload(selectedLanguages)}
            data-cy="document-download-selected-languages"
          >
            <ListItemText
              primary={<T keyName="document_download_selected_languages" />}
              secondary={selectedLanguages.join(', ')}
            />
          </MenuItem>
        ) : null}
        <MenuItem
          onClick={() => handleDownload(languages.map((l) => l.tag))}
          data-cy="document-download-all-languages"
        >
          <ListItemText
            primary={<T keyName="document_download_all_languages" />}
            secondary={
              <T
                keyName="document_download_language_count"
                params={{ count: languages.length }}
              />
            }
          />
        </MenuItem>
        <Divider />
        <ListSubheader sx={{ lineHeight: '32px' }}>
          <T keyName="document_download_one_language" />
        </ListSubheader>
        {languages.map((language) => (
          <MenuItem
            key={language.tag}
            onClick={() => handleDownload([language.tag])}
            data-cy="document-download-item"
            data-cy-language={language.tag}
          >
            <ListItemText
              primary={language.name}
              secondary={
                language.base ? (
                  <T keyName="document_download_original" />
                ) : (
                  <T
                    keyName="document_download_translated_percent"
                    params={{
                      percent: translatedPercent(document, language.tag),
                    }}
                  />
                )
              }
            />
          </MenuItem>
        ))}
      </Menu>
    </>
  );
};
