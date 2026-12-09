import { act, ReactNode } from 'react';
import { createRoot, Root } from 'react-dom/client';

import { GoToProjectPicker } from 'tg.component/security/goToProject/GoToProjectPicker';

let pickerQuery: Record<string, unknown> = {};
const queryCalls: { query: { params: { search?: string } } }[] = [];
const fetchNextPage = vi.fn();
const refetch = vi.fn();

vi.mock('react-router-dom', () => ({
  Link: ({ to, children, ...rest }: { to: string; children: ReactNode }) => (
    <a href={to} {...rest}>
      {children}
    </a>
  ),
}));

vi.mock('use-debounce', () => ({
  useDebounce: (value: unknown) => [value],
}));

vi.mock('tg.service/http/useQueryApi', () => ({
  useApiInfiniteQuery: (props: { query: { params: { search?: string } } }) => {
    queryCalls.push(props);
    return { fetchNextPage, refetch, ...pickerQuery };
  },
}));

vi.mock('@tolgee/react', () => ({
  T: ({ keyName }: { keyName: string }) => keyName,
  useTranslate: () => ({ t: (key: string) => key }),
}));

vi.mock('tg.component/layout/DashboardPage', () => ({
  DashboardPage: ({ children }: { children: ReactNode }) => <>{children}</>,
}));

vi.mock('tg.component/layout/CompactView', () => ({
  CompactView: ({ primaryContent }: { primaryContent: ReactNode }) => (
    <>{primaryContent}</>
  ),
}));

vi.mock('tg.component/common/avatar/AvatarImg', () => ({
  AvatarImg: () => null,
}));

vi.mock('tg.component/SmoothProgress', () => ({
  SmoothProgress: () => null,
}));

type TestProject = { id: number; name: string; org: string };

const page = (projects: TestProject[], totalPages = 1) => ({
  _embedded: {
    projects: projects.map(({ id, name, org }) => ({
      id,
      name,
      organizationOwner: { name: org, slug: org.toLowerCase() },
    })),
  },
  page: { number: 0, totalPages, totalElements: projects.length, size: 20 },
});

const rows = () =>
  Array.from(
    document.querySelectorAll<HTMLAnchorElement>(
      '[data-cy="go-to-project-item"]'
    )
  );

const searchInput = () =>
  document.querySelector<HTMLInputElement>(
    '[data-cy="go-to-project-search"] input'
  )!;

const typeIntoSearch = (value: string) => {
  const setter = Object.getOwnPropertyDescriptor(
    HTMLInputElement.prototype,
    'value'
  )!.set!;
  act(() => {
    setter.call(searchInput(), value);
    searchInput().dispatchEvent(new Event('input', { bubbles: true }));
  });
};

describe('GoToProjectPicker', () => {
  let root: Root;
  let container: HTMLDivElement;

  beforeAll(() => {
    (globalThis as any).IS_REACT_ACT_ENVIRONMENT = true;
  });

  beforeEach(() => {
    queryCalls.length = 0;
    fetchNextPage.mockClear();
    refetch.mockClear();
    container = document.createElement('div');
    document.body.appendChild(container);
    root = createRoot(container);
  });

  afterEach(() => {
    act(() => root.unmount());
    container.remove();
  });

  const render = (search = '?path=tasks') =>
    act(() => root.render(<GoToProjectPicker search={search} />));

  it('shows the organization name of each project', () => {
    pickerQuery = {
      data: {
        pages: [
          page([
            { id: 1, name: 'Website', org: 'Acme' },
            { id: 2, name: 'App', org: 'Globex' },
          ]),
        ],
      },
    };
    render();
    expect(rows().map((row) => row.textContent)).toEqual([
      'WebsiteAcme',
      'AppGlobex',
    ]);
  });

  it('tells apart two demo projects by organization', () => {
    pickerQuery = {
      data: {
        pages: [
          page([
            { id: 1, name: 'Demo project', org: 'Acme' },
            { id: 2, name: 'Demo project', org: 'Globex' },
          ]),
        ],
      },
    };
    render();
    expect(rows().map((row) => row.textContent)).toEqual([
      'Demo projectAcme',
      'Demo projectGlobex',
    ]);
  });

  it('links each row to the section with forwarded parameters', () => {
    pickerQuery = {
      data: { pages: [page([{ id: 4, name: 'Website', org: 'Acme' }])] },
    };
    render('?path=tasks&utm_source=newsletter');
    expect(rows()[0].getAttribute('href')).toBe(
      '/projects/4/tasks?utm_source=newsletter'
    );
  });

  it('sends the search text and keeps it while results load', () => {
    pickerQuery = {
      data: { pages: [page([{ id: 4, name: 'Website', org: 'Acme' }])] },
    };
    render();
    pickerQuery = { ...pickerQuery, isFetching: true };
    typeIntoSearch('web');
    expect(queryCalls[queryCalls.length - 1].query.params.search).toBe('web');
    expect(searchInput().value).toBe('web');
    expect(rows()).toHaveLength(1);
  });

  it('shows the empty message when the search finds nothing', () => {
    pickerQuery = { data: { pages: [page([])] } };
    render();
    expect(
      document.querySelector('[data-cy="go-to-project-empty"]')
    ).not.toBeNull();
  });

  it('loads the next page on request', () => {
    pickerQuery = {
      data: { pages: [page([{ id: 4, name: 'Website', org: 'Acme' }], 2)] },
      hasNextPage: true,
    };
    render();
    act(() => {
      document
        .querySelector<HTMLButtonElement>(
          '[data-cy="go-to-project-load-more"]'
        )!
        .click();
    });
    expect(fetchNextPage).toHaveBeenCalledTimes(1);
  });

  it('shows an error with a retry when the list fails to load', () => {
    pickerQuery = { data: undefined, isError: true };
    render();
    expect(
      document.querySelector('[data-cy="go-to-project-list-error"]')
    ).not.toBeNull();
    expect(
      document.querySelector('[data-cy="go-to-project-empty"]')
    ).toBeNull();
    act(() => {
      document
        .querySelector<HTMLButtonElement>('[data-cy="go-to-project-retry"]')!
        .click();
    });
    expect(refetch).toHaveBeenCalledTimes(1);
  });

  it('keeps the loaded rows when a later request fails', () => {
    pickerQuery = {
      data: { pages: [page([{ id: 4, name: 'Website', org: 'Acme' }])] },
      isError: true,
    };
    render();
    expect(rows()).toHaveLength(1);
    expect(
      document.querySelector('[data-cy="go-to-project-list-error"]')
    ).not.toBeNull();
  });
});
