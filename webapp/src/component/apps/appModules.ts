import { components } from 'tg.service/apiSchema.generated';

export const PROJECT_DASHBOARD_PAGE_MODULE = 'project-dashboard-page';

type AppWithModules = {
  id: number;
  modules: components['schemas']['AppManifestModulesDto'];
};

export type AppDashboardPage = {
  installId: number;
  moduleKey: string;
  title: string;
  icon: string;
  entry: string;
};

// '.' and '..' survive encodeURIComponent and collapse as URL dot segments,
// so a link built from them routes somewhere else.
const isRoutableModuleKey = (key: string) => key !== '.' && key !== '..';

export const getDashboardPages = (app: AppWithModules): AppDashboardPage[] =>
  (app.modules?.[PROJECT_DASHBOARD_PAGE_MODULE] ?? [])
    .filter((module) => isRoutableModuleKey(module.key))
    .map((module) => ({
      installId: app.id,
      moduleKey: module.key,
      title: module.title,
      icon: module.icon,
      entry: module.entry,
    }));
