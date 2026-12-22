import { Box } from '@mui/material';
import { TFnType, useTranslate } from '@tolgee/react';
import { useTranslationsSelector } from 'tg.views/projects/translations/context/TranslationsContext';

const blockTypeLabel = (t: TFnType, type?: string) => {
  const heading = type?.match(/^heading(\d)$/);
  if (heading) {
    return t('document_block_heading', { level: heading[1] });
  }
  switch (type) {
    case 'list_item':
      return t('document_block_list_item');
    case 'table_cell':
      return t('document_block_table_cell');
    case 'header':
      return t('document_block_header');
    case 'footer':
      return t('document_block_footer');
    case 'footnote':
      return t('document_block_footnote');
    default:
      return t('document_block_paragraph');
  }
};

export const useIsDocumentSource = (languageTag: string) =>
  useTranslationsSelector(
    (c) =>
      c.documentId !== undefined && c.translationsLanguages?.[0] === languageTag
  );

export const DocumentBlockLabel = ({
  type,
  position,
  className,
}: {
  type?: string;
  position?: number;
  className?: string;
}) => {
  const { t } = useTranslate();
  const typeLabel = blockTypeLabel(t, type);
  return (
    <Box
      className={className}
      data-cy="document-block-label"
      minWidth={0}
      color="text.secondary"
      typography="body2"
      whiteSpace="nowrap"
      overflow="hidden"
      textOverflow="ellipsis"
    >
      {position === undefined
        ? typeLabel
        : t('document_block_label', {
            position: position + 1,
            type: typeLabel,
          })}
    </Box>
  );
};
