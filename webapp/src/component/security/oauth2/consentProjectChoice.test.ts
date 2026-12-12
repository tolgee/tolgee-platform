import {
  NO_CHOICE,
  OrganizationChoice,
  ProjectChoice,
  chosenProjectId,
  initialProjectChoice,
  isChoiceComplete,
  offeredOrganizationScopes,
} from 'tg.component/security/oauth2/consentProjectChoice';

const project = { id: 7, name: 'Demo' };

describe('isChoiceComplete', () => {
  it('accepts "all projects"', () => {
    expect(isChoiceComplete({ kind: 'all' as const })).toBe(true);
  });

  it('accepts a single project once one is picked', () => {
    expect(isChoiceComplete({ kind: 'one', project })).toBe(true);
  });

  it('rejects "a single project" with none picked', () => {
    expect(isChoiceComplete({ kind: 'one', project: null })).toBe(false);
  });
});

describe('NO_CHOICE', () => {
  it('is not a complete choice', () => {
    expect(isChoiceComplete(NO_CHOICE)).toBe(false);
  });

  it('narrows nothing and names no project', () => {
    expect(chosenProjectId(NO_CHOICE)).toBeUndefined();
  });
});

describe('chosenProjectId', () => {
  it('does not narrow for "all projects"', () => {
    expect(chosenProjectId({ kind: 'all' as const })).toBeUndefined();
  });

  it('narrows to the picked project', () => {
    expect(chosenProjectId({ kind: 'one', project })).toBe(7);
  });

  it('does not narrow when a single project is chosen but not picked', () => {
    const choice: ProjectChoice = { kind: 'one', project: null };
    expect(chosenProjectId(choice)).toBeUndefined();
  });
});

describe('initialProjectChoice', () => {
  const hint = {
    ...project,
    organizationId: 3,
    organizationName: 'Hinted',
    organizationRole: 'MAINTAINER' as const,
  };
  const preferred = { id: 1, name: 'Acme', currentUserRole: 'OWNER' as const };
  const organizationScopes = ['organization-glossaries.manage'];

  it('preselects a resolved project hint', () => {
    expect(
      initialProjectChoice({ project: hint, organizationScopes: [] })
    ).toEqual({
      project: { kind: 'one', project },
    });
  });

  it('starts on no choice when the hint did not resolve', () => {
    expect(
      initialProjectChoice({ project: null, organizationScopes: [] })
    ).toEqual({
      project: NO_CHOICE,
    });
  });

  it('starts on no choice when the client named no project', () => {
    expect(initialProjectChoice({ organizationScopes: [] })).toEqual({
      project: NO_CHOICE,
    });
  });

  it('starts on the hinted project in its own organization when organization scopes are requested', () => {
    expect(
      initialProjectChoice({ project: hint, organizationScopes }, preferred)
    ).toEqual({
      project: { kind: 'one', project },
      organization: {
        kind: 'one',
        organization: { id: 3, name: 'Hinted', currentUserRole: 'MAINTAINER' },
      },
    });
  });

  it('starts on all projects of the default organization when organization scopes are requested without a hint', () => {
    expect(initialProjectChoice({ organizationScopes }, preferred)).toEqual({
      project: { kind: 'all' },
      organization: { kind: 'one', organization: preferred },
    });
  });

  it('starts on no project choice in the default organization when organization scopes are requested and the hint did not resolve', () => {
    expect(
      initialProjectChoice(
        { project: null, requestedProjectId: 7, organizationScopes },
        preferred
      )
    ).toEqual({
      project: NO_CHOICE,
      organization: { kind: 'one', organization: preferred },
    });
  });

  it('starts on all organizations when there is no default organization', () => {
    expect(initialProjectChoice({ organizationScopes })).toEqual({
      project: { kind: 'all' },
      organization: { kind: 'all' },
    });
  });
});

describe('offeredOrganizationScopes', () => {
  const requested = [
    'organization-glossaries.manage',
    'organization-glossary-terms.manage',
    'organization-projects.create',
  ];
  const scopesByRole = { MEMBER: [], MAINTAINER: requested, OWNER: requested };
  const organizationWithRole = (
    currentUserRole?: 'MEMBER' | 'MAINTAINER' | 'OWNER'
  ): OrganizationChoice => ({
    kind: 'one',
    organization: { id: 1, name: 'Acme', currentUserRole },
  });
  const offered = (organization: OrganizationChoice, project: ProjectChoice) =>
    offeredOrganizationScopes({
      requested,
      scopesByRole,
      organization,
      project,
    });

  it('offers every requested scope the role holds when all projects are chosen', () => {
    expect(offered(organizationWithRole('OWNER'), { kind: 'all' })).toEqual(
      requested
    );
  });

  it('drops project creation when a single project is chosen', () => {
    expect(
      offered(organizationWithRole('MAINTAINER'), {
        kind: 'one',
        project: { id: 7 },
      })
    ).toEqual([
      'organization-glossaries.manage',
      'organization-glossary-terms.manage',
    ]);
  });

  it('offers nothing in an organization where the role holds none of the scopes', () => {
    expect(offered(organizationWithRole('MEMBER'), { kind: 'all' })).toEqual(
      []
    );
  });

  it('offers nothing in an organization where the user has no role', () => {
    expect(offered(organizationWithRole(undefined), { kind: 'all' })).toEqual(
      []
    );
  });

  it('offers every requested scope for all organizations', () => {
    expect(offered({ kind: 'all' }, { kind: 'all' })).toEqual(requested);
  });

  it('never offers a scope the app did not request', () => {
    expect(
      offeredOrganizationScopes({
        requested: ['organization-glossaries.manage'],
        scopesByRole,
        organization: organizationWithRole('OWNER'),
        project: { kind: 'all' },
      })
    ).toEqual(['organization-glossaries.manage']);
  });
});
