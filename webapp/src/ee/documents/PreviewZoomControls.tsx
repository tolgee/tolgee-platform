import { Box, IconButton, Tooltip, Typography } from '@mui/material';
import { T, useTranslate } from '@tolgee/react';
import { ZoomIn, ZoomOut } from '@untitled-ui/icons-react';

export const ZOOMS = ['fit', 1, 1.5] as const;
export type Zoom = (typeof ZOOMS)[number];

export const PreviewZoomControls = ({
  zoomIndex,
  onChange,
}: {
  zoomIndex: number;
  onChange: (zoomIndex: number) => void;
}) => {
  const { t } = useTranslate();
  const zoom = ZOOMS[zoomIndex];
  return (
    <Box display="flex" alignItems="center">
      <Tooltip title={t('document_preview_zoom_out')}>
        <span>
          <IconButton
            size="small"
            disabled={zoomIndex === 0}
            onClick={() => onChange(zoomIndex - 1)}
            aria-label={t('document_preview_zoom_out')}
            data-cy="document-preview-zoom-out"
          >
            <ZoomOut width={18} height={18} />
          </IconButton>
        </span>
      </Tooltip>
      <Typography
        variant="caption"
        textAlign="center"
        minWidth={36}
        data-cy="document-preview-zoom"
      >
        {zoom === 'fit' ? (
          <T keyName="document_preview_zoom_fit" />
        ) : (
          <T keyName="document_preview_zoom_percent" params={{ zoom }} />
        )}
      </Typography>
      <Tooltip title={t('document_preview_zoom_in')}>
        <span>
          <IconButton
            size="small"
            disabled={zoomIndex === ZOOMS.length - 1}
            onClick={() => onChange(zoomIndex + 1)}
            aria-label={t('document_preview_zoom_in')}
            data-cy="document-preview-zoom-in"
          >
            <ZoomIn width={18} height={18} />
          </IconButton>
        </span>
      </Tooltip>
    </Box>
  );
};
