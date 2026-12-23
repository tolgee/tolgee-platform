import { useTranslate } from '@tolgee/react';
import { useListFormatter } from 'tg.hooks/useLocale';
import { ActivityCategory } from 'tg.views/projects/activityStream/activityCategories';
import { TreeGroup } from 'tg.views/projects/activityStream/ActivityFilterOptions';
import {
  useActivityActionHints,
  useActivityActionLabels,
} from 'tg.views/projects/activityStream/useActivityActionLabels';
import { useActivityCategoryLabels } from 'tg.views/projects/activityStream/useActivityCategoryLabels';
import { VisibleAction } from 'tg.views/projects/activityStream/visibleActions';

export const useActivityTree = (
  actions: VisibleAction[],
  selectedTypes: string[]
) => {
  const { t } = useTranslate();
  const formatList = useListFormatter();
  const categoryLabels = useActivityCategoryLabels();
  const actionLabels = useActivityActionLabels();
  const actionHints = useActivityActionHints();

  const categories = [...new Set(actions.map((a) => a.category))];
  const actionsOf = (category: ActivityCategory) =>
    actions.filter((a) => a.category === category);

  const groups: TreeGroup[] = categories.map((category) => ({
    value: category,
    label: categoryLabels[category],
    children: actionsOf(category).map(({ action, types }) => ({
      value: action,
      label: actionLabels[action],
      hint: actionHints[action],
      types,
    })),
  }));

  const getSummary = () => {
    const isSelected = ({ types }: VisibleAction) =>
      types.some((type) => selectedTypes.includes(type));
    const selected = actions.filter(isSelected);
    const fullCategories = categories.filter((c) =>
      actionsOf(c).every(isSelected)
    );
    const looseActions = selected.filter(
      (a) => !fullCategories.includes(a.category)
    );
    const unselectedCount = actions.length - selected.length;

    if (!selectedTypes.length) return t('activity_stream_no_activities');
    if (!unselectedCount) return t('activity_stream_all_activities');
    if (selected.length === 1 && looseActions.length === 1) {
      return actionLabels[selected[0].action];
    }
    if (unselectedCount < selected.length) {
      return t('activity_filter_all_except', { count: unselectedCount });
    }
    return formatList([
      ...fullCategories.map((c) => categoryLabels[c]),
      ...(looseActions.length || !fullCategories.length
        ? [
            t('activity_filter_activities_count', {
              count: looseActions.length,
            }),
          ]
        : []),
    ]);
  };

  return { groups, summary: getSummary() };
};
