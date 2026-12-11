import React, { act } from 'react';
import { createRoot, Root } from 'react-dom/client';

import { useReportAppPageOpened } from 'tg.views/projects/apps/useReportAppPageOpened';
import { AppDashboardPage } from 'tg.component/apps/appModules';
import { components } from 'tg.service/apiSchema.generated';

type ProjectAppModel = components['schemas']['ProjectAppModel'];

const reportEvent = vi.hoisted(() => vi.fn());

vi.mock('tg.hooks/useReportEvent', () => ({
  useReportEvent: () => reportEvent,
}));

(globalThis as any).IS_REACT_ACT_ENVIRONMENT = true;

const app = () =>
  ({
    id: 1,
    appId: 'com.example.app',
    name: 'Example',
  } as unknown as ProjectAppModel);

const page = (moduleKey = 'home'): AppDashboardPage => ({
  installId: 1,
  moduleKey,
  title: 'Home',
  icon: '📊',
  entry: 'index.html',
});

describe('useReportAppPageOpened', () => {
  let root: Root;
  let container: HTMLDivElement;

  const Probe = ({
    app,
    page,
  }: {
    app: ProjectAppModel | undefined;
    page: AppDashboardPage | undefined;
  }) => {
    useReportAppPageOpened(app, page);
    return null;
  };

  const render = (
    appValue: ProjectAppModel | undefined,
    pageValue: AppDashboardPage | undefined
  ) =>
    act(() => {
      root.render(<Probe app={appValue} page={pageValue} />);
    });

  beforeEach(() => {
    reportEvent.mockClear();
    container = document.createElement('div');
    document.body.appendChild(container);
    root = createRoot(container);
  });

  afterEach(() => {
    act(() => {
      root.unmount();
    });
    container.remove();
  });

  it('reports APP_OPENED once for a resolved page', () => {
    render(app(), page());
    expect(reportEvent).toHaveBeenCalledTimes(1);
    expect(reportEvent).toHaveBeenCalledWith('APP_OPENED', {
      appId: 'com.example.app',
      appName: 'Example',
      installId: 1,
    });
  });

  it('does not report again on a rerender with the same page', () => {
    render(app(), page());
    render(app(), page());
    expect(reportEvent).toHaveBeenCalledTimes(1);
  });

  it('reports again when a different page of the install opens', () => {
    render(app(), page('home'));
    render(app(), page('stats'));
    expect(reportEvent).toHaveBeenCalledTimes(2);
  });

  it('reports nothing for an unresolved module key', () => {
    render(app(), undefined);
    expect(reportEvent).not.toHaveBeenCalled();
  });
});
