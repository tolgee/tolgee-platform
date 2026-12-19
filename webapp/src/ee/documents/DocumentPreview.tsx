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
import {
  Maximize01,
  Minimize01,
  XClose,
  ZoomIn,
  ZoomOut,
} from '@untitled-ui/icons-react';
import { useQuery } from 'react-query';

import { useApiQuery } from 'tg.service/http/useQueryApi';
import { apiV2HttpService } from 'tg.service/http/ApiV2HttpService';
import { ApiError } from 'tg.service/http/ApiError';
import { TranslatedError } from 'tg.translationTools/TranslatedError';
import { useGlobalContext } from 'tg.globalContext/GlobalContext';
import {
  useTranslationsActions,
  useTranslationsSelector,
} from 'tg.views/projects/translations/context/TranslationsContext';
import { useHeaderNsContext } from 'tg.views/projects/translations/context/HeaderNsContext';
import { components } from 'tg.service/apiSchema.generated';

type PreviewPageModel = components['schemas']['PreviewPageModel'];
type SegmentBoxModel = components['schemas']['SegmentBoxModel'];

const REFRESH_DEBOUNCE_MS = 1500;
const ZOOMS = ['fit', 1, 1.5] as const;
type Zoom = (typeof ZOOMS)[number];
const CSS_PX_PER_POINT = 96 / 72;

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
  gap: 8px;
  padding: 6px 8px 6px 12px;
  border-bottom: 1px solid ${({ theme }) => theme.palette.divider1};
`;

const StyledPages = styled('div')`
  flex: 1;
  overflow: auto;
  padding: 12px;
  display: grid;
  gap: 12px;
  align-content: start;
`;

const StyledPage = styled('div')`
  position: relative;
  background: white;
  box-shadow: 0 1px 4px rgba(0, 0, 0, 0.2);

  & img {
    display: block;
    width: 100%;
    height: 100%;
  }
`;

const StyledBox = styled('button')`
  position: absolute;
  padding: 0;
  border: 0;
  border-radius: 2px;
  background: transparent;
  cursor: pointer;
  outline-offset: 2px;

  &:hover,
  &:focus-visible {
    outline: 1px solid ${({ theme }) => theme.palette.primary.light};
  }

  &.active {
    outline: 2px solid ${({ theme }) => theme.palette.primary.main};
    background: ${({ theme }) => theme.palette.primary.main}22;
  }
`;

const PreviewPage = ({
  page,
  version,
  boxes,
  activeKeyId,
  onSelect,
  scrollRoot,
  zoom,
}: {
  zoom: Zoom;
  page: PreviewPageModel;
  version: number;
  boxes: SegmentBoxModel[];
  activeKeyId: number | undefined;
  onSelect: (keyId: number) => void;
  scrollRoot: HTMLElement | null;
}) => {
  const { t } = useTranslate();
  const pageRef = useRef<HTMLDivElement>(null);
  const [visible, setVisible] = useState(false);

  useEffect(() => {
    const element = pageRef.current;
    if (!element || visible) return;
    const observer = new IntersectionObserver(
      (entries) => {
        if (entries.some((e) => e.isIntersecting)) setVisible(true);
      },
      { root: scrollRoot, rootMargin: '300px 0px' }
    );
    observer.observe(element);
    return () => observer.disconnect();
  }, [visible, scrollRoot]);

  const image = useQuery(
    ['documentPreviewPage', page.imageUrl, version],
    () => apiV2HttpService.getFile(page.imageUrl.replace(/^\/v2\//, '')),
    { keepPreviousData: true, staleTime: Infinity, enabled: visible }
  );
  const [src, setSrc] = useState<string>();

  useEffect(() => {
    if (!image.data) return;
    const url = URL.createObjectURL(image.data);
    setSrc(url);
    return () => URL.revokeObjectURL(url);
  }, [image.data]);

  return (
    <StyledPage
      ref={pageRef}
      style={{
        aspectRatio: `${page.width} / ${page.height}`,
        width:
          zoom === 'fit' ? undefined : page.width * CSS_PX_PER_POINT * zoom,
      }}
      data-cy="document-preview-page"
    >
      {src && (
        <img
          src={src}
          alt={t('document_preview_page_alt', { page: page.index + 1 })}
        />
      )}
      {boxes.map((box, i) => {
        const active = box.keyId === activeKeyId;
        return (
          <StyledBox
            key={i}
            className={active ? 'active' : undefined}
            data-preview-active={active || undefined}
            data-cy="document-preview-box"
            data-cy-active={active}
            aria-label={t('document_preview_select_paragraph')}
            onClick={() => onSelect(box.keyId)}
            style={{
              left: `${(box.x / page.width) * 100}%`,
              top: `${(box.y / page.height) * 100}%`,
              width: `${(box.w / page.width) * 100}%`,
              height: `${(box.h / page.height) * 100}%`,
            }}
          />
        );
      })}
    </StyledPage>
  );
};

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

  const translations = useTranslationsSelector((c) => c.translations);
  const reactList = useTranslationsSelector((c) => c.reactList);
  const hasMoreToFetch = useTranslationsSelector((c) => c.hasMoreToFetch);
  const { setEdit, fetchMore } = useTranslationsActions();
  const [pendingKeyId, setPendingKeyId] = useState<number>();

  useEffect(() => {
    if (pendingKeyId === undefined || !translations) return;
    const index = translations.findIndex((k) => k.keyId === pendingKeyId);
    if (index === -1) {
      if (hasMoreToFetch) fetchMore();
      else setPendingKeyId(undefined);
      return;
    }
    setPendingKeyId(undefined);
    reactList?.scrollAround(index);
    // the row registers its editor element only after the list renders it
    setTimeout(() =>
      setEdit({ keyId: pendingKeyId, language: targetLanguage ?? baseLanguage })
    );
  }, [pendingKeyId, translations]);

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
        <Box display="flex" alignItems="center">
          <Tooltip title={t('document_preview_zoom_out')}>
            <span>
              <IconButton
                size="small"
                disabled={zoomIndex === 0}
                onClick={() => setZoomIndex(zoomIndex - 1)}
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
                onClick={() => setZoomIndex(zoomIndex + 1)}
                aria-label={t('document_preview_zoom_in')}
                data-cy="document-preview-zoom-in"
              >
                <ZoomIn width={18} height={18} />
              </IconButton>
            </span>
          </Tooltip>
        </Box>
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
            version={preview.dataUpdatedAt}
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
