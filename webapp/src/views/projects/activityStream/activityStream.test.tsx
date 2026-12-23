import { describe, expect, it } from 'vitest';
import { ProjectActivityModel } from 'tg.component/activity/types';
import { fitsTranslationTable } from 'tg.component/activity/ActivityDetail/ActivityTranslationChanges';
import { fitsKeyCreatedTable } from 'tg.component/activity/ActivityDetail/ActivityKeyCreatedChanges';
import { getUniqueItems } from 'tg.views/projects/activityStream/useActivityPages';
import {
  hasAllEntities,
  ModifiedEntity,
  splitForTable,
} from 'tg.component/activity/ActivityDetail/revisionEntities';
import { getActivityPhrase } from 'tg.views/projects/activityStream/activityPhrase';
import { getRevisionObject } from 'tg.views/projects/activityStream/revisionObject';
import { getVisibleActions } from 'tg.views/projects/activityStream/visibleActions';

const key = (name: string) => ({
  entityClass: 'Key',
  entityId: 1,
  data: { name: name as any },
  relations: {},
});
const language = (tag: string) => ({
  entityClass: 'Language',
  entityId: 2,
  data: { tag, name: tag, flagEmoji: '' } as any,
  relations: {},
});
const translation = (
  tag: string,
  modifications: ModifiedEntity['modifications']
): ModifiedEntity => ({
  entityClass: 'Translation',
  entityId: 3,
  modifications,
  relations: { key: key('greeting'), language: language(tag) },
});
const change = (old: unknown, value: unknown) => ({ old, new: value } as any);
const revision = (
  type: ProjectActivityModel['type'],
  rest: Partial<ProjectActivityModel> = {}
) => ({ revisionId: 1, timestamp: 0, type, ...rest } as ProjectActivityModel);

describe('getActivityPhrase', () => {
  const phraseKey = (data: ProjectActivityModel) =>
    getActivityPhrase(data, {
      actor: <b>Anna</b>,
      baseTag: 'en',
      getServiceName: String,
    })?.props.keyName;
  const withText = (tag: string, old?: string, value?: string) =>
    revision('SET_TRANSLATIONS', {
      modifiedEntities: {
        Translation: [translation(tag, { text: change(old, value) })],
      },
    });
  const withState = (...states: string[]) =>
    revision('SET_TRANSLATION_STATE', {
      modifiedEntities: {
        Translation: states.map((state) =>
          translation('de', { state: change('UNTRANSLATED', state) })
        ),
      },
    });

  const withPublic = (value: boolean) =>
    revision('EDIT_PROJECT', {
      modifiedEntities: {
        Project: [
          {
            entityClass: 'Project',
            entityId: 1,
            modifications: { public: change(!value, value) },
          },
        ],
      },
    });

  it.each([
    ['base_changed', withText('en', 'Hi', 'Hello')],
    ['translated', withText('de', undefined, 'Hallo')],
    ['translation_changed', withText('de', 'Hi', 'Hallo')],
    ['translation_deleted', withText('en', 'Hi', undefined)],
    ['reviewed', withState('REVIEWED')],
    ['state_changed', withState('REVIEWED', 'TRANSLATED')],
    [
      'unreviewed',
      revision('BATCH_SET_TRANSLATION_STATE', {
        params: { state: 'TRANSLATED' as any },
      }),
    ],
    ['project_opened', withPublic(true)],
    ['project_closed', withPublic(false)],
    ['project_changed', revision('EDIT_PROJECT')],
  ])('describes %s', (phrase, data) => {
    expect(phraseKey(data)).toBe(`activity_phrase_${phrase}`);
  });

  it('leaves an unknown type to its label', () => {
    expect(phraseKey(revision('UNKNOWN'))).toBe(undefined);
  });
});

describe('getRevisionObject', () => {
  const deletedKeys = (...names: string[]) => ({
    Key: names.map((name, i) => ({
      entityClass: 'Key',
      entityId: i,
      description: { name: name as any },
    })),
  });

  it.each([
    ['two keys', deletedKeys('a', 'b'), 2, ['a', 'b'], 0],
    ['more keys', deletedKeys('a', 'b', 'c'), 3, ['a', 'b'], 1],
    ['more keys than listed', deletedKeys('a'), 30, ['a'], 29],
  ])('names %s', (_, modifiedEntities, count, names, moreCount) => {
    const data = revision('KEY_SOFT_DELETE', {
      modifiedEntities,
      counts: { Key: count },
    });
    expect(getRevisionObject(data, true)).toEqual({
      type: 'keys',
      names,
      moreCount,
    });
  });

  it('counts keys of the same name separately', () => {
    const translationOf = (keyId: number) => ({
      entityClass: 'Translation',
      entityId: keyId,
      relations: { key: { ...key('title'), entityId: keyId } },
    });
    const data = revision('BATCH_SET_TRANSLATION_STATE', {
      modifiedEntities: {
        Translation: [translationOf(1), translationOf(2), translationOf(2)],
      },
    });
    expect(getRevisionObject(data, false)).toMatchObject({
      type: 'keys',
      names: ['title', 'title'],
    });
  });

  it('does not name keys removed by an import', () => {
    const importedKey = (name: string, modifications: any) => ({
      ...deletedKeys(name).Key[0],
      modifications,
    });
    const data = revision('IMPORT', {
      modifiedEntities: {
        Key: [
          importedKey('removed', { name: change('removed', undefined) }),
          importedKey('added', { name: change(undefined, 'added') }),
        ],
      },
      params: { KeyCount: 1, TranslationCount: 0 } as any,
    });
    expect(getRevisionObject(data, false)).toEqual({
      type: 'keys',
      names: ['added'],
      moreCount: 0,
    });
  });

  it('counts what is not listed', () => {
    expect(
      getRevisionObject(revision('IMPORT', { counts: { Key: 50 } }), false)
    ).toEqual({ type: 'keyCount', count: 50 });
    expect(
      getRevisionObject(
        revision('AUTO_TRANSLATE', { counts: { Translation: 50 } }),
        false
      )
    ).toEqual({ type: 'translationCount', count: 50 });
  });

  it('separates changed languages from the ones which got outdated', () => {
    const data = revision('SET_TRANSLATIONS', {
      modifiedEntities: {
        Translation: [
          translation('en', { text: change('Hi', 'Hello') }),
          translation('de', { outdated: change(false, true) }),
        ],
      },
    });
    expect(getRevisionObject(data, true)).toMatchObject({
      type: 'outdated',
      keyName: 'greeting',
      changed: [{ tag: 'en' }],
      outdated: [{ tag: 'de' }],
    });
  });

  it('leaves the object to the references', () => {
    expect(getRevisionObject(revision('CREATE_LANGUAGE'), true)).toBe(
      undefined
    );
  });
});

describe('getVisibleActions', () => {
  const actions = (types: ProjectActivityModel['type'][] | undefined) =>
    getVisibleActions(types).map((a) => a.action);

  it('offers what the project has, with mentions next to comments', () => {
    expect(actions(['CREATE_KEY', 'TRANSLATION_COMMENT_ADD'])).toEqual([
      'KEY_CREATED',
      'COMMENT_ADDED',
      'COMMENT_MENTION',
    ]);
  });

  it('offers everything when the present types are not known', () => {
    expect(actions(undefined).length).toBeGreaterThan(30);
  });
});

describe('fitsTranslationTable', () => {
  it('needs something to show for every translation', () => {
    const changed = translation('en', { text: change('Hi', 'Hello') });
    expect(fitsTranslationTable([changed])).toBe(true);
    expect(fitsTranslationTable([changed, translation('de', {})])).toBe(false);
    expect(fitsTranslationTable([])).toBe(false);
  });
});

describe('splitForTable', () => {
  const keyEntity = (
    entityId: number,
    modifications: ModifiedEntity['modifications']
  ): ModifiedEntity => ({ entityClass: 'Key', entityId, modifications });
  const text = translation('de', { text: change(undefined, 'Hallo') });
  const split = (...entities: ModifiedEntity[]) =>
    splitForTable(entities, (e) => fitsTranslationTable([e]));

  it('marks a created key in the table instead of listing it', () => {
    const created = keyEntity(1, { name: change(undefined, 'greeting') });
    expect(split(created, text)).toEqual({
      inTable: [text],
      createdKeyIds: [1],
      rest: [],
    });
  });

  it('lists a renamed key and a created key without a translation', () => {
    const renamed = keyEntity(1, { name: change('hello', 'greeting') });
    const untranslated = keyEntity(9, { name: change(undefined, 'empty') });
    expect(split(renamed, untranslated, text)).toEqual({
      inTable: [text],
      createdKeyIds: [],
      rest: [renamed, untranslated],
    });
  });
});

describe('fitsKeyCreatedTable', () => {
  const createdKey = (modifications: ModifiedEntity['modifications']) => ({
    entityClass: 'Key',
    entityId: 1,
    modifications,
  });
  const named = createdKey({ name: change(undefined, 'greeting') });
  const text = { text: change(undefined, 'Hello') };

  it('needs a column for every change', () => {
    const fits = (entities: Record<string, ModifiedEntity[]>) =>
      fitsKeyCreatedTable(entities, 'en');
    expect(fits({ Key: [named], Translation: [translation('en', text)] })).toBe(
      true
    );
    expect(fits({ Key: [named], Translation: [translation('de', text)] })).toBe(
      false
    );
    expect(
      fits({ Key: [createdKey({ maxCharLimit: change(undefined, 20) })] })
    ).toBe(false);
    expect(fits({})).toBe(false);
  });
});

describe('getUniqueItems', () => {
  it('lists a revision repeated on the next page once', () => {
    const page = (...ids: number[]) => ({
      _embedded: {
        activities: ids.map((revisionId) => ({
          ...revision('CREATE_KEY'),
          revisionId,
        })),
      },
    });
    const items = getUniqueItems([page(3, 2), page(2, 1), {}]);
    expect(items.map((i) => i.revisionId)).toEqual([3, 2, 1]);
  });
});

describe('hasAllEntities', () => {
  const entity = { entityClass: 'Key', entityId: 1 };

  it('is false when only counts came for some class', () => {
    expect(
      hasAllEntities({
        modifiedEntities: { Key: [entity] },
        counts: { Key: 1, Translation: 50 },
      })
    ).toBe(false);
    expect(hasAllEntities({ counts: { Key: 50 } })).toBe(false);
  });

  it('is true for everything listed or not counted', () => {
    expect(
      hasAllEntities({
        modifiedEntities: { Key: [entity] },
        counts: { Key: 1 },
      })
    ).toBe(true);
    expect(hasAllEntities({ modifiedEntities: { Key: [entity] } })).toBe(true);
  });
});
