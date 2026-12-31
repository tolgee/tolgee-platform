import { components } from 'tg.service/apiSchema.generated';
import { getTranslationPermissions } from 'tg.views/projects/translations/cell/editorMainActions/getEditorActions';

type ProjectModel = components['schemas']['ProjectModel'];
type TaskModel = components['schemas']['KeyTaskViewModel'];
type Scope = NonNullable<ProjectModel['computedPermission']['scopes']>[number];

const ENGLISH = 1;
const FRENCH = 2;

const canIgnoreFrenchQaIssues = (
  scopes: Scope[],
  translateLanguageIds: number[],
  taskType?: TaskModel['type']
) =>
  getTranslationPermissions({
    project: {
      computedPermission: { scopes, translateLanguageIds },
    } as ProjectModel,
    languageId: FRENCH,
    tasks: taskType && [
      { languageId: FRENCH, userAssigned: true, type: taskType } as TaskModel,
    ],
  }).canIgnoreQaIssues;

describe('canIgnoreQaIssues', () => {
  it('requires translate access to the language', () => {
    expect(canIgnoreFrenchQaIssues(['translations.edit'], [FRENCH])).toBe(true);
    expect(canIgnoreFrenchQaIssues(['translations.edit'], [ENGLISH])).toBe(
      false
    );
    expect(canIgnoreFrenchQaIssues(['translations.view'], [])).toBe(false);
  });

  it('allows the assignee of a translate task', () => {
    const scopes: Scope[] = ['translations.edit', 'tasks.assigned-access'];
    expect(canIgnoreFrenchQaIssues(scopes, [ENGLISH], 'TRANSLATE')).toBe(true);
    expect(canIgnoreFrenchQaIssues(scopes, [ENGLISH], 'REVIEW')).toBe(false);
  });

  it('requires both scopes from the assignee', () => {
    expect(
      canIgnoreFrenchQaIssues(['translations.edit'], [ENGLISH], 'TRANSLATE')
    ).toBe(false);
    expect(
      canIgnoreFrenchQaIssues(['tasks.assigned-access'], [], 'TRANSLATE')
    ).toBe(false);
  });
});
