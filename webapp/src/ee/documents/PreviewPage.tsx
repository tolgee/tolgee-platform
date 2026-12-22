import { useEffect, useRef, useState } from 'react';
import { alpha, styled } from '@mui/material';
import { useTranslate } from '@tolgee/react';
import { useQuery } from 'react-query';

import { apiV2HttpService } from 'tg.service/http/ApiV2HttpService';
import { components } from 'tg.service/apiSchema.generated';
import { Zoom } from 'tg.ee.module/documents/PreviewZoomControls';

type PreviewPageModel = components['schemas']['PreviewPageModel'];
type SegmentBoxModel = components['schemas']['SegmentBoxModel'];

const CSS_PX_PER_POINT = 96 / 72;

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
    background: ${({ theme }) => alpha(theme.palette.primary.main, 0.13)};
  }
`;

export const PreviewPage = ({
  page,
  boxes,
  activeKeyId,
  onSelect,
  scrollRoot,
  zoom,
}: {
  zoom: Zoom;
  page: PreviewPageModel;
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
    ['documentPreviewPage', page.imageUrl],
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
