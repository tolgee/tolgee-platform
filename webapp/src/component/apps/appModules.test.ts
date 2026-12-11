import { getDashboardPages } from 'tg.component/apps/appModules';

const appWith = (keys: string[]) => ({
  id: 1,
  modules: {
    'project-dashboard-page': keys.map((key) => ({
      key,
      title: `Title ${key}`,
      icon: '📊',
      entry: 'index.html',
    })),
  },
});

describe('getDashboardPages', () => {
  it('maps modules to dashboard pages', () => {
    expect(getDashboardPages(appWith(['overview']))).toEqual([
      {
        installId: 1,
        moduleKey: 'overview',
        title: 'Title overview',
        icon: '📊',
        entry: 'index.html',
      },
    ]);
  });

  it('drops dot-only module keys that would collapse as URL dot segments', () => {
    const pages = getDashboardPages(appWith(['.', '..', 'stats']));
    expect(pages.map((p) => p.moduleKey)).toEqual(['stats']);
  });

  it('returns no pages without the dashboard page module', () => {
    expect(getDashboardPages({ id: 1, modules: {} })).toEqual([]);
  });
});
