import { useEffect, useRef } from 'react';

import { useReportEvent } from 'tg.hooks/useReportEvent';
import { components } from 'tg.service/apiSchema.generated';
import { AppDashboardPage } from 'tg.component/apps/appModules';

type ProjectAppModel = components['schemas']['ProjectAppModel'];

/** Reports APP_OPENED once per resolved page; an unresolved module key reports nothing. */
export function useReportAppPageOpened(
  app: ProjectAppModel | undefined,
  page: AppDashboardPage | undefined
) {
  const reportEvent = useReportEvent();
  const reportedKeyRef = useRef<string | null>(null);

  useEffect(() => {
    if (!app || !page) {
      return;
    }
    const key = `${page.installId}:${page.moduleKey}`;
    if (reportedKeyRef.current !== key) {
      reportedKeyRef.current = key;
      reportEvent('APP_OPENED', {
        appId: app.appId,
        appName: app.name,
        installId: page.installId,
      });
    }
  }, [app, page]);
}
