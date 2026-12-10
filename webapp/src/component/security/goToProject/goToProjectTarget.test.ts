import {
  goToProjectTarget,
  projectSection,
} from 'tg.component/security/goToProject/goToProjectTarget';

describe('projectSection', () => {
  it.each([
    ['ai/context-data', 'ai/context-data'],
    ['manage/permissions', 'manage/permissions'],
    ['import', 'import'],
    ['/import/', 'import'],
    ['languages/12', 'languages/12'],
    ['manage/edit/advanced', 'manage/edit/advanced'],
  ])('accepts %s', (raw, expected) => {
    expect(projectSection(raw)).toBe(expected);
  });

  it.each([
    [null],
    [''],
    ['/'],
    ['../../admin'],
    ['./translations'],
    ['translations/../../admin'],
    ['%2e%2e/admin'],
    ['%252e%252e'],
    ['//evil.com'],
    ['https://evil.com'],
    ['a\\b'],
    ['a:b'],
    ['translations?search=x'],
    ['translations#top'],
    ['%E0%A4%A'],
    ['tasks//import'],
    ['import with space'],
  ])('rejects %s', (raw) => {
    expect(projectSection(raw)).toBeUndefined();
  });
});

describe('goToProjectTarget', () => {
  it('opens the section and forwards other parameters', () => {
    expect(goToProjectTarget(5, '?path=tasks&utm_source=newsletter')).toBe(
      '/projects/5/tasks?utm_source=newsletter'
    );
  });

  it('opens the project main page without a trailing question mark', () => {
    expect(goToProjectTarget(5, '')).toBe('/projects/5');
  });

  it('opens the project main page for a rejected section', () => {
    expect(goToProjectTarget(5, '?path=..%2F..%2Fadmin')).toBe('/projects/5');
  });

  it('never names a branch', () => {
    expect(goToProjectTarget(5, '?path=translations')).toBe(
      '/projects/5/translations'
    );
  });

  it('keeps several extra parameters with their names, values and order', () => {
    expect(
      goToProjectTarget(
        5,
        '?utm_source=newsletter&path=import&utm_medium=email&utm_campaign=onboarding%20week'
      )
    ).toBe(
      '/projects/5/import?utm_source=newsletter&utm_medium=email&utm_campaign=onboarding+week'
    );
  });
});
