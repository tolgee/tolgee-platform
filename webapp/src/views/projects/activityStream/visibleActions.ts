import { ActionType } from 'tg.component/activity/types';
import {
  ACTIVITY_ACTIONS,
  ActivityAction,
  ActivityCategory,
  FilterableType,
  MENTION_FILTER,
} from 'tg.views/projects/activityStream/activityCategories';

export type VisibleAction = {
  category: ActivityCategory;
  action: ActivityAction;
  types: string[];
};

const ALL_ACTIONS: VisibleAction[] = Object.entries(ACTIVITY_ACTIONS).flatMap(
  ([category, actions]) =>
    Object.entries(actions as Record<string, readonly FilterableType[]>).map(
      ([action, types]) => ({
        category: category as ActivityCategory,
        action: action as ActivityAction,
        types: [...types],
      })
    )
);

export const getVisibleActions = (presentTypes: ActionType[] | undefined) => {
  if (!presentTypes) return ALL_ACTIONS;
  const present: string[] = [...presentTypes];
  if (MENTIONING_TYPES.some((type) => present.includes(type))) {
    present.push(MENTION_FILTER);
  }
  return ALL_ACTIONS.filter(({ types }) =>
    types.some((type) => present.includes(type))
  );
};

const MENTIONING_TYPES: ActionType[] = [
  'TRANSLATION_COMMENT_ADD',
  'TRANSLATION_COMMENT_EDIT',
];
