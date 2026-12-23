import { useTranslate } from '@tolgee/react';
import { ActivityAction } from 'tg.views/projects/activityStream/activityCategories';

export const useActivityActionHints = (): Partial<
  Record<ActivityAction, string>
> => {
  const { t } = useTranslate();
  return {
    COMMENT_MENTION: t('activity_action_comment_mention_hint'),
    KEY_EDITED: t('activity_action_key_edited_hint'),
    KEY_DELETED: t('activity_action_key_deleted_hint'),
    TRANSLATION_EDITED: t('activity_action_translation_edited_hint'),
    TRANSLATION_OUTDATED: t('activity_action_translation_outdated_hint'),
    COMMENT_RESOLVED: t('activity_action_comment_resolved_hint'),
    LABEL_ASSIGNED: t('activity_action_label_assigned_hint'),
    TM_PROJECT_SETTINGS: t('activity_action_tm_project_settings_hint'),
    PROJECT_SETTINGS: t('activity_action_project_settings_hint'),
    CONTENT_DELIVERY: t('activity_action_content_delivery_hint'),
    BRANCHES: t('activity_action_branches_hint'),
    QA_ISSUES: t('activity_action_qa_issues_hint'),
  };
};

export const useActivityActionLabels = (): Record<ActivityAction, string> => {
  const { t } = useTranslate();
  return {
    KEY_CREATED: t('activity_action_key_created'),
    KEY_EDITED: t('activity_action_key_edited'),
    KEY_DELETED: t('activity_action_key_deleted'),
    KEY_RESTORED: t('activity_action_key_restored'),
    TRANSLATION_EDITED: t('activity_action_translation_edited'),
    TRANSLATION_CLEARED: t('activity_action_translation_cleared'),
    TRANSLATION_COPIED: t('activity_action_translation_copied'),
    TRANSLATION_OUTDATED: t('activity_action_translation_outdated'),
    STATE_CHANGED: t('activity_action_state_changed'),
    AI_REVIEWED: t('activity_action_ai_reviewed'),
    MACHINE_TRANSLATED: t('activity_action_machine_translated'),
    TRANSLATED_FROM_TM: t('activity_action_translated_from_tm'),
    AUTO_TRANSLATION_DISMISSED: t('activity_action_auto_translation_dismissed'),
    IMPORTED: t('activity_stream_category_imports'),
    COMMENT_ADDED: t('activity_action_comment_added'),
    COMMENT_MENTION: t('activity_action_comment_mention'),
    COMMENT_EDITED: t('activity_action_comment_edited'),
    COMMENT_RESOLVED: t('activity_action_comment_resolved'),
    COMMENT_DELETED: t('activity_action_comment_deleted'),
    SUGGESTION_ADDED: t('activity_action_suggestion_added'),
    SUGGESTION_ACCEPTED: t('activity_action_suggestion_accepted'),
    SUGGESTION_DECLINED: t('activity_action_suggestion_declined'),
    SUGGESTION_REACTIVATED: t('activity_action_suggestion_reactivated'),
    SUGGESTION_DELETED: t('activity_action_suggestion_deleted'),
    SCREENSHOT_ADDED: t('activity_action_screenshot_added'),
    SCREENSHOT_REMOVED: t('activity_action_screenshot_removed'),
    LABEL_ASSIGNED: t('activity_action_label_assigned'),
    LABEL_MANAGED: t('activity_action_label_managed'),
    TASK_CREATED: t('activity_action_task_created'),
    TASK_UPDATED: t('activity_action_task_updated'),
    TASK_FINISHED: t('activity_action_task_finished'),
    TASK_CLOSED: t('activity_action_task_closed'),
    TASK_REOPENED: t('activity_action_task_reopened'),
    LANGUAGE_ADDED: t('activity_action_language_added'),
    LANGUAGE_EDITED: t('activity_action_language_edited'),
    LANGUAGE_DELETED: t('activity_action_language_deleted'),
    TM_PROJECT_SETTINGS: t('activity_category_translation_memory'),
    PROJECT_SETTINGS: t('activity_action_project_settings'),
    WEBHOOKS: t('activity_action_webhooks'),
    CONTENT_DELIVERY: t('activity_action_content_delivery'),
    AI_REVIEW_SETTINGS: t('activity_action_ai_review_settings'),
    AI_PROMPTS: t('activity_action_ai_prompts'),
    BRANCHES: t('activity_action_branches'),
    QA_ISSUES: t('activity_action_qa_issues'),
  };
};
