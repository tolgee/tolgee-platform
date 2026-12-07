import { useEffect, useRef } from 'react';

import { useReportEvent } from 'tg.hooks/useReportEvent';
import { components } from 'tg.service/apiSchema.generated';

type ProjectAppModel = components['schemas']['ProjectAppModel'];

export function useReportAppPageOpened(
  app: ProjectAppModel | undefined,
  installId: number,
  moduleKey: string
) {
  const reportEvent = useReportEvent();
  const reportedKeyRef = useRef<string | null>(null);

  useEffect(() => {
    const key = `${installId}:${moduleKey}`;
    if (app && reportedKeyRef.current !== key) {
      reportedKeyRef.current = key;
      reportEvent('APP_OPENED', {
        appId: app.appId,
        appName: app.name,
        installId,
      });
    }
  }, [app, installId, moduleKey]);
}
