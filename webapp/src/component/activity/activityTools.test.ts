import { describe, expect, it } from 'vitest';
import { buildActivity } from 'tg.component/activity/activityTools';
import { ActivityModel } from 'tg.component/activity/types';

const editProject = (modifications: Record<string, unknown>): ActivityModel =>
  ({
    revisionId: 1,
    timestamp: 0,
    type: 'EDIT_PROJECT',
    modifiedEntities: {
      Project: [{ entityId: 1, entityClass: 'Project', modifications }],
    },
  } as unknown as ActivityModel);

const titleKey = (model: ActivityModel) =>
  buildActivity(model).translation?.()?.props.keyName;

describe('EDIT_PROJECT activity title', () => {
  it('marks a project opened to community translation', () => {
    expect(titleKey(editProject({ public: { old: false, new: true } }))).toBe(
      'activity_project_opened'
    );
  });

  it('marks a project closed to community translation', () => {
    expect(titleKey(editProject({ public: { old: true, new: false } }))).toBe(
      'activity_project_closed'
    );
  });

  it('keeps the plain title for other project edits', () => {
    expect(titleKey(editProject({ name: { old: 'a', new: 'b' } }))).toBe(
      'activity_edit_project'
    );
  });
});

describe('IMPORT activity title', () => {
  const importTitle = (params?: Record<string, number>) =>
    buildActivity({
      revisionId: 1,
      timestamp: 0,
      type: 'IMPORT',
      params,
    } as unknown as ActivityModel).translation?.()?.props;

  it('counts keys when the import created some', () => {
    expect(importTitle({ KeyCount: 2, TranslationCount: 4 })).toMatchObject({
      keyName: 'activity_import',
      params: { KeyCount: 2, TranslationCount: 4 },
    });
  });

  it('counts translations when no key was created', () => {
    expect(importTitle({ KeyCount: 0, TranslationCount: 4 })).toMatchObject({
      keyName: 'activity_import_translations',
      params: { TranslationCount: 4 },
    });
  });

  it('counts nothing when the import neither created keys nor changed translations', () => {
    expect(importTitle()?.keyName).toBe('activity_import_data');
  });
});

describe('comment activity mentions', () => {
  const commentActivity = {
    revisionId: 2,
    timestamp: 0,
    type: 'TRANSLATION_COMMENT_ADD',
    params: { mentionedUsers: [{ id: 8, name: 'Tom Novak' }] },
    modifiedEntities: {
      TranslationComment: [
        {
          entityId: 1,
          entityClass: 'TranslationComment',
          modifications: { text: { old: null, new: '@[user:8] hi!' } },
          description: { text: '@[user:8] hi!' },
        },
      ],
    },
  } as unknown as ActivityModel;

  it('shows mentioned people by name', () => {
    const comment = buildActivity(commentActivity).entities.find(
      (e) => e.type === 'TranslationComment'
    );
    expect(comment?.fields[0].value.new).toBe('@Tom Novak hi!');
    expect(comment?.references).toContainEqual({
      type: 'comment',
      text: '@Tom Novak hi!',
    });
  });
});
