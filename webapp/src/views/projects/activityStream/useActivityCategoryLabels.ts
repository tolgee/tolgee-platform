import { useTranslate } from '@tolgee/react';
import { ActivityCategory } from 'tg.views/projects/activityStream/activityCategories';

export const useActivityCategoryLabels = (): Record<
  ActivityCategory,
  string
> => {
  const { t } = useTranslate();
  return {
    KEYS: t('activity_stream_category_keys'),
    TRANSLATIONS: t('activity_stream_category_translations'),
    REVIEWS: t('activity_stream_category_reviews'),
    MACHINE_TRANSLATION: t('activity_stream_category_mt'),
    IMPORTS: t('activity_stream_category_imports'),
    COMMENTS: t('activity_stream_category_comments'),
    SUGGESTIONS: t('activity_stream_category_suggestions'),
    SCREENSHOTS: t('activity_stream_category_screenshots'),
    LABELS: t('activity_stream_category_labels'),
    TASKS: t('activity_stream_category_tasks'),
    LANGUAGES: t('activity_stream_category_languages'),
    TRANSLATION_MEMORY: t('activity_category_translation_memory'),
    PROJECT: t('activity_stream_category_project'),
  };
};
