import { components } from 'tg.service/apiSchema.generated';
import { Project } from 'tg.component/projectSearchSelect/types';

export type ConsentOrganization = Pick<
  components['schemas']['OrganizationModel'],
  'id' | 'name' | 'currentUserRole'
>;

export type OrganizationChoice =
  | { kind: 'all' }
  | { kind: 'one'; organization: ConsentOrganization };

export type ProjectChoice =
  | { kind: 'unset' }
  | { kind: 'all' }
  | { kind: 'one'; project: Project | null };

export const NO_CHOICE: ProjectChoice = { kind: 'unset' };

export const isChoiceComplete = (choice: ProjectChoice): boolean => {
  if (choice.kind === 'all') return true;
  if (choice.kind === 'one') return choice.project !== null;
  return false;
};

export const chosenProjectId = (choice: ProjectChoice): number | undefined =>
  choice.kind === 'one' && choice.project ? choice.project.id : undefined;

type HintedProject = {
  id: number;
  name: string;
  organizationId: number;
  organizationName: string;
  organizationRole?: ConsentOrganization['currentUserRole'];
};

/**
 * What the screen starts on. A resolved `project` hint is pre-selected, in the organization that owns it, so the
 * extension's own flow completes without touching the picker. Without a hint, a request for organization scopes starts
 * on all projects of the default organization; any other request has to be chosen.
 */
export const initialProjectChoice = (
  info: { project?: HintedProject | null; organizationScopes: string[] },
  defaultOrganization?: ConsentOrganization
): { project: ProjectChoice; organization?: OrganizationChoice } => {
  const hint = info.project;
  const project: ProjectChoice = hint
    ? { kind: 'one', project: { id: hint.id, name: hint.name } }
    : NO_CHOICE;
  if (!info.organizationScopes.length) {
    return { project };
  }
  if (hint) {
    return {
      project,
      organization: {
        kind: 'one',
        organization: {
          id: hint.organizationId,
          name: hint.organizationName,
          currentUserRole: hint.organizationRole,
        },
      },
    };
  }
  return {
    project: { kind: 'all' },
    organization: defaultOrganization
      ? { kind: 'one', organization: defaultOrganization }
      : { kind: 'all' },
  };
};

export const PROJECT_CREATION_SCOPE = 'organization-projects.create';

export const offeredOrganizationScopes = (params: {
  requested: string[];
  scopesByRole: Record<string, string[]>;
  organization: OrganizationChoice;
  project: ProjectChoice;
}): string[] => {
  const { requested, scopesByRole, organization, project } = params;
  const held =
    organization.kind === 'all'
      ? requested
      : scopesByRole[organization.organization.currentUserRole ?? ''] ?? [];
  return requested.filter(
    (scope) =>
      held.includes(scope) &&
      !(project.kind === 'one' && scope === PROJECT_CREATION_SCOPE)
  );
};
