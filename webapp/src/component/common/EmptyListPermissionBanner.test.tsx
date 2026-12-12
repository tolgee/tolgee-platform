import { act } from 'react';
import { createRoot } from 'react-dom/client';

import { EmptyListPermissionBanner } from 'tg.component/common/EmptyListPermissionBanner';

const ORGANIZATION_ID = 1;

let globalServerRole: 'USER' | 'ADMIN' | 'SUPPORTER';
let preferredOrganization: { id: number; limitedView: boolean } | undefined;

vi.mock('tg.globalContext/GlobalContext', () => ({
  useGlobalContext: (selector: (c: unknown) => unknown) =>
    selector({
      initialData: { userInfo: { globalServerRole }, preferredOrganization },
    }),
  useGlobalActions: () => ({}),
}));

vi.mock('@tolgee/react', () => ({
  T: ({ keyName }: { keyName: string }) => keyName,
}));

const renderedText = () => {
  const container = document.createElement('div');
  act(() => {
    createRoot(container).render(
      <EmptyListPermissionBanner
        organizationId={ORGANIZATION_ID}
        managedBy="organization"
      />
    );
  });
  return container.textContent;
};

describe('EmptyListPermissionBanner', () => {
  beforeAll(() => {
    (globalThis as any).IS_REACT_ACT_ENVIRONMENT = true;
  });

  beforeEach(() => {
    globalServerRole = 'USER';
    preferredOrganization = { id: ORGANIZATION_ID, limitedView: false };
  });

  it('is shown to a regular user of the organization', () => {
    expect(renderedText()).toBe('empty_list_no_permission_organization');
  });

  it.each(['ADMIN', 'SUPPORTER'] as const)(
    'is hidden from a server %s',
    (role) => {
      globalServerRole = role;
      expect(renderedText()).toBe('');
    }
  );

  it('is hidden from an outsider', () => {
    preferredOrganization = { id: ORGANIZATION_ID, limitedView: true };
    expect(renderedText()).toBe('');
  });

  it('is hidden while another organization is still preferred', () => {
    preferredOrganization = { id: 2, limitedView: false };
    expect(renderedText()).toBe('');
  });

  it('is hidden from a guest', () => {
    preferredOrganization = undefined;
    expect(renderedText()).toBe('');
  });
});
