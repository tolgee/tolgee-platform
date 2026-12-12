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

/**
 * What the picker starts on. A resolved `project` hint is pre-selected so the extension's own flow completes without
 * touching the picker; anything else has to be chosen, because no other value is one the user approved.
 */
export const initialProjectChoice = (info: {
  project?: { id: number; name: string } | null;
}): ProjectChoice =>
  info.project
    ? { kind: 'one', project: { id: info.project.id, name: info.project.name } }
    : NO_CHOICE;

const PROJECT_CREATION_SCOPE = 'organization-projects.create';

/**
 * The requested organization scopes the current choice can grant: the ones the user's role in the chosen
 * organization holds, without project creation when the grant is narrowed to a single project.
 */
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
