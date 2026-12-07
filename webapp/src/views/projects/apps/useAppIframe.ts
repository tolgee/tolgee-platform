import { useEffect, useMemo, useRef } from 'react';
import { Palette, useTheme } from '@mui/material';

import { getAbsoluteApiUrl } from 'tg.service/http/getAbsoluteApiUrl';
import { useAppToken } from 'tg.views/projects/apps/useAppToken';

const TOLGEE_APP_PROTOCOL_VERSION = 1;

export type UseAppIframeOptions = {
  installId: number;
  projectId: number;
  organizationId: number | null;
  baseUrl: string;
  entry: string;
};

export type UseAppIframeResult = {
  iframeRef: React.RefObject<HTMLIFrameElement>;
  iframeSrc: string | null;
  tokenFailed: boolean;
};

export function useAppIframe(options: UseAppIframeOptions): UseAppIframeResult {
  const { installId, projectId, organizationId, baseUrl, entry } = options;

  const { token, failed: tokenFailed } = useAppToken(organizationId, installId);
  const iframeRef = useRef<HTMLIFrameElement>(null);
  const readyReceivedRef = useRef(false);
  const sentTokenRef = useRef<string | null>(null);

  const appOrigin = useMemo(() => safeOrigin(baseUrl), [baseUrl]);
  const iframeSrc = useMemo(
    () => (appOrigin ? safeResolve(baseUrl, entry) : null),
    [appOrigin, baseUrl, entry]
  );

  const apiUrl = getAbsoluteApiUrl();

  const muiTheme = useTheme();
  const appTheme = useMemo(
    () => toIframeTheme(muiTheme.palette),
    [muiTheme.palette.mode]
  );

  const sendInit = () => {
    if (!appOrigin || !token || !iframeRef.current?.contentWindow) return;
    iframeRef.current.contentWindow.postMessage(
      {
        type: 'tolgee-app:init',
        protocolVersion: TOLGEE_APP_PROTOCOL_VERSION,
        token,
        apiUrl,
        organizationId,
        projectId,
        theme: appTheme,
      },
      appOrigin
    );
    sentTokenRef.current = token;
  };

  useEffect(() => {
    readyReceivedRef.current = false;
    sentTokenRef.current = null;
  }, [installId, iframeSrc]);

  useEffect(() => {
    if (!appOrigin) return;

    const handler = (event: MessageEvent) => {
      if (event.origin !== appOrigin) return;
      if (event.source !== iframeRef.current?.contentWindow) return;
      const data = event.data;
      if (!data || typeof data !== 'object') return;

      if (data.type === 'tolgee-app:ready') {
        readyReceivedRef.current = true;
        sendInit();
      }
    };
    window.addEventListener('message', handler);
    return () => window.removeEventListener('message', handler);
  }, [appOrigin, token, apiUrl, organizationId, projectId, appTheme]);

  // Covers a token that arrives only after the app's 'tolgee-app:ready'.
  useEffect(() => {
    if (!readyReceivedRef.current || sentTokenRef.current !== null) return;
    sendInit();
  }, [token, appOrigin]);

  useEffect(() => {
    if (sentTokenRef.current === null || !appOrigin || !token) return;
    if (token === sentTokenRef.current) return;
    sentTokenRef.current = token;
    iframeRef.current?.contentWindow?.postMessage(
      { type: 'tolgee-app:token-changed', token },
      appOrigin
    );
  }, [token, appOrigin]);

  useEffect(() => {
    if (sentTokenRef.current === null || !appOrigin) return;
    iframeRef.current?.contentWindow?.postMessage(
      { type: 'tolgee-app:theme-changed', theme: appTheme },
      appOrigin
    );
  }, [appTheme, appOrigin]);

  return { iframeRef, iframeSrc, tokenFailed };
}

export function safeOrigin(url: string): string | null {
  try {
    return new URL(url).origin;
  } catch {
    return null;
  }
}

/** Must resolve exactly like the backend's manifest validation (`URI(baseUrl).resolve(entry)`). */
export function safeResolve(baseUrl: string, entry: string): string | null {
  try {
    return new URL(entry, baseUrl).toString();
  } catch {
    return null;
  }
}

/** Curated palette handed to the iframe (see SDK TolgeeAppTheme). */
type IframeTheme = {
  mode: 'light' | 'dark';
  colors: {
    background: string;
    backgroundPaper: string;
    text: string;
    textSecondary: string;
    primary: string;
    primaryContrast: string;
    divider: string;
    error: string;
  };
};

function toIframeTheme(palette: Palette): IframeTheme {
  return {
    mode: palette.mode,
    colors: {
      background: palette.background.default,
      backgroundPaper: palette.background.paper,
      text: palette.text.primary,
      textSecondary: palette.text.secondary,
      primary: palette.primary.main,
      primaryContrast: palette.primary.contrastText,
      divider: palette.divider,
      error: palette.error.main,
    },
  };
}
