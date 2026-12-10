import { act, ReactNode } from 'react';
import { createRoot, Root } from 'react-dom/client';

import GoToProjectView from 'tg.component/security/goToProject/GoToProjectView';

let search = '';
let countQuery: Record<string, unknown> = {};
let pickerQuery: Record<string, unknown> = {};

vi.mock('react-router-dom', () => ({
  useLocation: () => ({ search }),
  Redirect: ({ to }: { to: string }) => <a data-redirect-to={to} />,
  Link: ({ to, children }: { to: string; children: ReactNode }) => (
    <a href={to}>{children}</a>
  ),
}));

vi.mock('tg.service/http/useQueryApi', () => ({
  useApiQuery: () => countQuery,
  useApiInfiniteQuery: () => pickerQuery,
}));

vi.mock('@tolgee/react', () => ({
  T: ({ keyName }: { keyName: string }) => keyName,
  useTranslate: () => ({ t: (key: string) => key }),
}));

vi.mock('tg.component/layout/DashboardPage', () => ({
  DashboardPage: ({ children }: { children: ReactNode }) => <>{children}</>,
}));

vi.mock('tg.component/layout/CompactView', () => ({
  CompactView: ({
    alerts,
    primaryContent,
  }: {
    alerts?: ReactNode;
    primaryContent: ReactNode;
  }) => (
    <>
      {alerts}
      {primaryContent}
    </>
  ),
}));

vi.mock('tg.component/common/FullPageLoading', () => ({
  FullPageLoading: () => <div data-full-page-loading />,
}));

vi.mock('tg.component/common/avatar/AvatarImg', () => ({
  AvatarImg: () => null,
}));

vi.mock('tg.component/SmoothProgress', () => ({
  SmoothProgress: () => null,
}));

const projectsPage = (
  projects: { id: number; name: string }[],
  totalElements = projects.length
) => ({
  _embedded: {
    projects: projects.map((p) => ({
      ...p,
      organizationOwner: { name: 'Acme', slug: 'acme' },
    })),
  },
  page: { number: 0, totalPages: 1, totalElements, size: 20 },
});

const redirectTarget = () =>
  document
    .querySelector('[data-redirect-to]')
    ?.getAttribute('data-redirect-to') ?? undefined;

describe('GoToProjectView', () => {
  let root: Root;
  let container: HTMLDivElement;

  beforeAll(() => {
    (globalThis as any).IS_REACT_ACT_ENVIRONMENT = true;
  });

  beforeEach(() => {
    search = '';
    pickerQuery = { data: undefined, isFetching: false };
    container = document.createElement('div');
    document.body.appendChild(container);
    root = createRoot(container);
  });

  afterEach(() => {
    act(() => root.unmount());
    container.remove();
  });

  const render = () => act(() => root.render(<GoToProjectView />));

  it('sends a user without projects to the create project form', () => {
    countQuery = { data: projectsPage([]), isLoading: false };
    render();
    expect(redirectTarget()).toBe('/projects/add');
  });

  it('keeps tracking tags on the create project redirect', () => {
    search = '?path=import&utm_source=newsletter';
    countQuery = { data: projectsPage([]), isLoading: false };
    render();
    expect(redirectTarget()).toBe('/projects/add?utm_source=newsletter');
  });

  it('opens the section of the only project', () => {
    search = '?path=import';
    countQuery = { data: projectsPage([{ id: 7, name: 'Demo' }]) };
    render();
    expect(redirectTarget()).toBe('/projects/7/import');
  });

  it('opens the project main page when the section is rejected', () => {
    search = '?path=../../admin';
    countQuery = { data: projectsPage([{ id: 7, name: 'Demo' }]) };
    render();
    expect(redirectTarget()).toBe('/projects/7');
  });

  it('keeps tracking tags on the redirect', () => {
    search = '?path=import&utm_source=newsletter';
    countQuery = { data: projectsPage([{ id: 7, name: 'Demo' }]) };
    render();
    expect(redirectTarget()).toBe('/projects/7/import?utm_source=newsletter');
  });

  it('shows the picker for several projects', () => {
    countQuery = { data: projectsPage([{ id: 7, name: 'Demo' }], 2) };
    render();
    expect(redirectTarget()).toBeUndefined();
    expect(
      document.querySelector('[data-cy="go-to-project-picker"]')
    ).not.toBeNull();
  });

  it('keeps the picker open when a search finds one project or none', () => {
    countQuery = { data: projectsPage([{ id: 7, name: 'Demo' }], 2) };
    pickerQuery = {
      data: { pages: [projectsPage([{ id: 8, name: 'Mine' }])] },
    };
    render();
    expect(redirectTarget()).toBeUndefined();

    pickerQuery = { data: { pages: [projectsPage([])] } };
    render();
    expect(redirectTarget()).toBeUndefined();
    expect(
      document.querySelector('[data-cy="go-to-project-picker"]')
    ).not.toBeNull();
  });

  it('shows the loading page and no redirect while projects load', () => {
    countQuery = { data: undefined, isLoading: true };
    render();
    expect(redirectTarget()).toBeUndefined();
    expect(document.querySelector('[data-full-page-loading]')).not.toBeNull();
  });

  it('shows an error and no redirect when loading projects fails', () => {
    countQuery = { data: undefined, isError: true };
    render();
    expect(redirectTarget()).toBeUndefined();
    expect(
      document.querySelector('[data-cy="go-to-project-error"]')
    ).not.toBeNull();
  });
});
