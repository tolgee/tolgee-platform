import { useEffect, useRef, useState } from 'react';
import {
  Alert,
  Box,
  IconButton,
  LinearProgress,
  styled,
  ToggleButton,
  ToggleButtonGroup,
  Tooltip,
  Typography,
} from '@mui/material';
import { T, useTranslate } from '@tolgee/react';
import { Maximize01, Minimize01, XClose } from '@untitled-ui/icons-react';

import { useApiQuery } from 'tg.service/http/useQueryApi';
import { ApiError } from 'tg.service/http/ApiError';
import { TranslatedError } from 'tg.translationTools/TranslatedError';
import { useGlobalContext } from 'tg.globalContext/GlobalContext';
import { useTranslationsSelector } from 'tg.views/projects/translations/context/TranslationsContext';
import { useHeaderNsContext } from 'tg.views/projects/translations/context/HeaderNsContext';
import { PreviewPage } from 'tg.ee.module/documents/PreviewPage';
import {
  PreviewZoomControls,
  ZOOMS,
} from 'tg.ee.module/documents/PreviewZoomControls';
import { useJumpToKey } from 'tg.ee.module/documents/useJumpToKey';

const REFRESH_DEBOUNCE_MS = 1500;

const StyledContainer = styled('div')`
  position: sticky;
  box-sizing: border-box;
  display: flex;
  flex-direction: column;
  border-left: 1px solid ${({ theme }) => theme.palette.divider1};
  background: ${({ theme }) => theme.palette.tokens.background['paper-3']};
`;

const StyledHeader = styled('div')`
  display: flex;
  align-items: center;
  gap: ${({ theme }) => theme.spacing(1)};
  padding: ${({ theme }) => theme.spacing(0.75, 1, 0.75, 1.5)};
  border-bottom: 1px solid ${({ theme }) => theme.palette.divider1};
`;

const StyledPages = styled('div')`
  flex: 1;
  overflow: auto;
  padding: ${({ theme }) => theme.spacing(1.5)};
  display: grid;
  gap: ${({ theme }) => theme.spacing(1.5)};
  align-content: start;
`;

type Props = {
  projectId: number;
  documentId: number;
  width: number;
  wide: boolean;
  onToggleWide: () => void;
  onClose: () => void;
};

export const DocumentPreview = ({
  projectId,
  documentId,
  width,
  wide,
  onToggleWide,
  onClose,
}: Props) => {
  const { t } = useTranslate();
  const pagesRef = useRef<HTMLDivElement>(null);
  const [zoomIndex, setZoomIndex] = useState(0);
  const zoom = ZOOMS[zoomIndex];
  const topBannerHeight = useGlobalContext((c) => c.layout.topBannerHeight);
  const topBarHeight = useGlobalContext((c) => c.layout.topBarHeight);
  const floatingBannerHeight = useHeaderNsContext(
    (c) => c?.floatingBannerHeight ?? 0
  );
  const top = topBannerHeight + topBarHeight + floatingBannerHeight;

  const baseLanguage = useTranslationsSelector((c) => c.baseLanguage);
  const languages = useTranslationsSelector((c) => c.languages);
  const selectedLanguages = useTranslationsSelector((c) => c.selectedLanguages);
  const cursorLanguage = useTranslationsSelector((c) => c.cursor?.language);
  const activeKeyId = useTranslationsSelector((c) => c.cursor?.keyId);

  const [lastTarget, setLastTarget] = useState<string>();
  useEffect(() => {
    if (cursorLanguage && cursorLanguage !== baseLanguage) {
      setLastTarget(cursorLanguage);
    }
  }, [cursorLanguage]);
  const targetLanguage =
    lastTarget ?? selectedLanguages?.find((tag) => tag !== baseLanguage);

  const [showSource, setShowSource] = useState(false);
  const previewLanguage =
    showSource || !targetLanguage ? baseLanguage : targetLanguage;

  const preview = useApiQuery({
    url: '/v2/projects/{projectId}/documents/{documentId}/preview',
    method: 'get',
    path: { projectId, documentId },
    query: { languageTag: previewLanguage },
    options: { keepPreviousData: true, enabled: Boolean(previewLanguage) },
    fetchOptions: { disableErrorNotification: true },
  });

  const textsSignature = useTranslationsSelector((c) =>
    c.translations
      ?.map((k) => k.translations[previewLanguage]?.text ?? '')
      .join('\u0000')
  );

  useEffect(() => {
    const timer = setTimeout(() => {
      if (preview.isFetched) preview.refetch();
    }, REFRESH_DEBOUNCE_MS);
    return () => clearTimeout(timer);
  }, [textsSignature]);

  useEffect(() => {
    const container = pagesRef.current;
    const box = container?.querySelector('[data-preview-active]');
    if (!container || !box) return;
    const boxRect = box.getBoundingClientRect();
    const containerRect = container.getBoundingClientRect();
    container.scrollTo({
      left: container.scrollLeft + boxRect.left - containerRect.left - 12,
      top:
        container.scrollTop +
        boxRect.top -
        containerRect.top -
        container.clientHeight / 3,
      behavior: 'smooth',
    });
  }, [activeKeyId, preview.data, zoom]);

  const setPendingKeyId = useJumpToKey(targetLanguage ?? baseLanguage);

  const errorCode = (preview.error as ApiError | null)?.code;
  const targetName = languages?.find((l) => l.tag === targetLanguage)?.name;
  const baseName = languages?.find((l) => l.tag === baseLanguage)?.name;

  return (
    <StyledContainer
      style={{ top, height: `calc(100vh - ${top}px)`, width }}
      data-cy="document-preview"
    >
      <StyledHeader>
        <Typography variant="subtitle2" sx={{ flex: 1 }}>
          <T keyName="document_preview_title" />
        </Typography>
        {targetLanguage && (
          <ToggleButtonGroup
            size="small"
            exclusive
            value={showSource ? 'source' : 'target'}
            onChange={(_, value) => value && setShowSource(value === 'source')}
            sx={{ '& .MuiToggleButton-root': { py: 0.25, px: 1 } }}
          >
            <ToggleButton value="source" data-cy="document-preview-source">
              {baseName ?? baseLanguage}
            </ToggleButton>
            <ToggleButton value="target" data-cy="document-preview-target">
              {targetName ?? targetLanguage}
            </ToggleButton>
          </ToggleButtonGroup>
        )}
        <PreviewZoomControls zoomIndex={zoomIndex} onChange={setZoomIndex} />
        <Tooltip
          title={
            wide ? t('document_preview_narrow') : t('document_preview_widen')
          }
        >
          <IconButton
            size="small"
            onClick={onToggleWide}
            aria-label={
              wide ? t('document_preview_narrow') : t('document_preview_widen')
            }
            aria-pressed={wide}
            data-cy="document-preview-wide"
          >
            {wide ? (
              <Minimize01 width={18} height={18} />
            ) : (
              <Maximize01 width={18} height={18} />
            )}
          </IconButton>
        </Tooltip>
        <Tooltip title={t('document_preview_hide')}>
          <IconButton
            size="small"
            onClick={onClose}
            aria-label={t('document_preview_hide')}
            data-cy="document-preview-hide"
          >
            <XClose width={18} height={18} />
          </IconButton>
        </Tooltip>
      </StyledHeader>
      <Box height={4}>{preview.isFetching && <LinearProgress />}</Box>
      {errorCode && (
        <Alert
          severity="warning"
          sx={{ m: 1 }}
          data-cy="document-preview-error"
        >
          <TranslatedError code={errorCode} />
        </Alert>
      )}
      <StyledPages ref={pagesRef}>
        {preview.data?.pages.map((page) => (
          <PreviewPage
            key={page.index}
            page={page}
            boxes={preview.data!.segments.filter((b) => b.page === page.index)}
            activeKeyId={activeKeyId}
            onSelect={setPendingKeyId}
            scrollRoot={pagesRef.current}
            zoom={zoom}
          />
        ))}
      </StyledPages>
    </StyledContainer>
  );
};
