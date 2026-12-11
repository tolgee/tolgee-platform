import { diffScopes } from 'tg.views/organizations/apps/installedApps/diffScopes';

describe('diffScopes', () => {
  it('partitions requested scopes against the granted ones', () => {
    expect(
      diffScopes(
        ['keys.view', 'translations.view'],
        ['translations.view', 'translations.edit']
      )
    ).toEqual({
      added: ['translations.edit'],
      kept: ['translations.view'],
      removed: ['keys.view'],
    });
  });

  it('marks everything added when nothing was granted', () => {
    expect(diffScopes([], ['keys.view'])).toEqual({
      added: ['keys.view'],
      kept: [],
      removed: [],
    });
  });

  it('marks everything removed when nothing is requested', () => {
    expect(diffScopes(['keys.view'], [])).toEqual({
      added: [],
      kept: [],
      removed: ['keys.view'],
    });
  });

  it('keeps every scope and adds or removes nothing when the sets are identical', () => {
    expect(diffScopes(['keys.view'], ['keys.view'])).toEqual({
      added: [],
      kept: ['keys.view'],
      removed: [],
    });
  });
});
