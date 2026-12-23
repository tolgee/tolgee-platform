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
  const importWith = (counts: Record<string, number>) =>
    ({ revisionId: 1, timestamp: 0, type: 'IMPORT', counts } as ActivityModel);

  it('counts keys when the import created some', () => {
    expect(titleKey(importWith({ Key: 2, Translation: 4 }))).toBe(
      'activity_import'
    );
  });

  it('counts translations when no key was created', () => {
    const title = buildActivity(importWith({ Translation: 4 })).translation?.();
    expect(title?.props).toMatchObject({
      keyName: 'activity_import_translations',
      params: { TranslationCount: 4 },
    });
  });

  it('counts nothing when only key details changed', () => {
    expect(titleKey(importWith({ KeyMeta: 3 }))).toBe(
      'activity_import_key_details'
    );
  });
});

describe('screenshot activity', () => {
  it('names the key', () => {
    const activity = buildActivity({
      revisionId: 1,
      timestamp: 0,
      type: 'SCREENSHOT_ADD',
      modifiedEntities: {
        Screenshot: [
          {
            entityId: 1,
            entityClass: 'Screenshot',
            relations: {
              key: { entityId: 5, entityClass: 'Key', data: { name: 'title' } },
            },
          },
        ],
      },
    } as unknown as ActivityModel);
    expect(activity.references).toEqual([
      expect.objectContaining({ type: 'key', id: 5, keyName: 'title' }),
    ]);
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
