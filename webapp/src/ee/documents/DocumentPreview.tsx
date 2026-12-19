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
import { XClose } from '@untitled-ui/icons-react';
import { useQuery } from 'react-query';

import { useApiQuery } from 'tg.service/http/useQueryApi';
import { apiV2HttpService } from 'tg.service/http/ApiV2HttpService';
import { ApiError } from 'tg.service/http/ApiError';
import { TranslatedError } from 'tg.translationTools/TranslatedError';
import { useGlobalContext } from 'tg.globalContext/GlobalContext';
import { useTranslationsSelector } from 'tg.views/projects/translations/context/TranslationsContext';
import { useHeaderNsContext } from 'tg.views/projects/translations/context/HeaderNsContext';
import { components } from 'tg.service/apiSchema.generated';

type PreviewPageModel = components['schemas']['PreviewPageModel'];
type SegmentBoxModel = components['schemas']['SegmentBoxModel'];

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
  gap: 8px;
  padding: 6px 8px 6px 12px;
  border-bottom: 1px solid ${({ theme }) => theme.palette.divider1};
`;

const StyledPages = styled('div')`
  flex: 1;
  overflow-y: auto;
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

const StyledBox = styled('div')`
  position: absolute;
  outline: 2px solid ${({ theme }) => theme.palette.primary.main};
  outline-offset: 2px;
  border-radius: 2px;
  background: ${({ theme }) => theme.palette.primary.main}22;
  pointer-events: none;
`;

const PreviewPage = ({
  page,
  version,
  activeBoxes,
}: {
  page: PreviewPageModel;
  version: number;
  activeBoxes: SegmentBoxModel[];
}) => {
  const { t } = useTranslate();
  // shortcut: every page image is loaded eagerly, load only visible pages when long documents get slow
  const image = useQuery(
    ['documentPreviewPage', page.imageUrl, version],
    () => apiV2HttpService.getFile(page.imageUrl.replace(/^\/v2\//, '')),
    { keepPreviousData: true, staleTime: Infinity }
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
      style={{ aspectRatio: `${page.width} / ${page.height}` }}
      data-cy="document-preview-page"
    >
      {src && (
        <img
          src={src}
          alt={t('document_preview_page_alt', { page: page.index + 1 })}
        />
      )}
      {activeBoxes.map((box, i) => (
        <StyledBox
          key={i}
          data-preview-active
          data-cy="document-preview-active-box"
          style={{
            left: `${(box.x / page.width) * 100}%`,
            top: `${(box.y / page.height) * 100}%`,
            width: `${(box.w / page.width) * 100}%`,
            height: `${(box.h / page.height) * 100}%`,
          }}
        />
      ))}
    </StyledPage>
  );
};

type Props = {
  projectId: number;
  documentId: number;
  width: number;
  onClose: () => void;
};

export const DocumentPreview = ({
  projectId,
  documentId,
  width,
  onClose,
}: Props) => {
  const { t } = useTranslate();
  const pagesRef = useRef<HTMLDivElement>(null);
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

  const activeBoxes =
    preview.data?.segments.filter((s) => s.keyId === activeKeyId) ?? [];

  useEffect(() => {
    const container = pagesRef.current;
    const box = container?.querySelector('[data-preview-active]');
    if (!container || !box) return;
    const boxRect = box.getBoundingClientRect();
    const containerRect = container.getBoundingClientRect();
    container.scrollTo({
      top:
        container.scrollTop +
        boxRect.top -
        containerRect.top -
        container.clientHeight / 3,
      behavior: 'smooth',
    });
  }, [activeKeyId, preview.data]);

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
      <StyledPages ref={pagesRef}>
        {errorCode && (
          <Alert severity="warning" data-cy="document-preview-error">
            <TranslatedError code={errorCode} />
          </Alert>
        )}
        {preview.data?.pages.map((page) => (
          <PreviewPage
            key={page.index}
            page={page}
            version={preview.dataUpdatedAt}
            activeBoxes={activeBoxes.filter((b) => b.page === page.index)}
          />
        ))}
      </StyledPages>
    </StyledContainer>
  );
};
