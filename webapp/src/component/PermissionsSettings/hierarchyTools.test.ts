import {
  isBaseLanguageExcludedFromView,
  isNodeDisabled,
} from 'tg.component/PermissionsSettings/hierarchyTools';
import {
  LanguageModel,
  PermissionAdvancedState,
  PermissionModelScope,
} from 'tg.component/PermissionsSettings/types';

const scopes = (...values: string[]) => values as PermissionModelScope[];

describe('isNodeDisabled', () => {
  it('disables a node whose scopes are all locked by the application', () => {
    expect(
      isNodeDisabled({
        myScopes: scopes('keys.view'),
        lockedScopes: scopes('keys.view'),
        blockingScopes: scopes(),
      })
    ).toBe(true);
  });

  it('leaves an optional scope toggleable when only some of the tree is locked', () => {
    expect(
      isNodeDisabled({
        myScopes: scopes('keys.edit'),
        lockedScopes: scopes('keys.view'),
        blockingScopes: scopes(),
      })
    ).toBe(false);
  });

  it('still blocks a scope another checked scope depends on when a locked set is supplied', () => {
    expect(
      isNodeDisabled({
        myScopes: scopes('keys.view'),
        lockedScopes: scopes(),
        blockingScopes: scopes('keys.edit'),
      })
    ).toBe(true);
  });

  it('blocks on dependencies when no locked set is supplied at all', () => {
    expect(
      isNodeDisabled({
        myScopes: scopes('keys.view'),
        lockedScopes: undefined,
        blockingScopes: scopes('keys.edit'),
      })
    ).toBe(true);
  });

  it('leaves a node alone when neither reason applies', () => {
    expect(
      isNodeDisabled({
        myScopes: scopes('keys.view'),
        lockedScopes: undefined,
        blockingScopes: scopes(),
      })
    ).toBe(false);
  });

  it('does not lock a node that owns no scopes', () => {
    expect(
      isNodeDisabled({
        myScopes: scopes(),
        lockedScopes: scopes(),
        blockingScopes: scopes(),
      })
    ).toBe(false);
  });
});

describe('isBaseLanguageExcludedFromView', () => {
  const allLangs = [
    { id: 1, base: true },
    { id: 2, base: false },
  ] as LanguageModel[];

  it('is excluded when view is limited to other languages', () => {
    expect(excluded('translations.view', [2])).toBe(true);
  });

  it('is not excluded when the base language is selected', () => {
    expect(excluded('translations.view', [1, 2])).toBe(false);
  });

  it('is not excluded when no languages are selected, which means all', () => {
    expect(excluded('translations.view', [])).toBe(false);
  });

  it('is not excluded when the view scope is off', () => {
    expect(excluded('keys.view', [2])).toBe(false);
  });

  const excluded = (scope: string, viewLanguages: number[]) =>
    isBaseLanguageExcludedFromView(
      { scopes: scopes(scope), viewLanguages } as PermissionAdvancedState,
      allLangs
    );
});
