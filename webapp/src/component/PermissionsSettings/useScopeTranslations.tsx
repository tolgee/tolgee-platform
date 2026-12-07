import { useTranslate } from '@tolgee/react';
import { PermissionModelScope } from './types';

export const useScopeTranslations = () => {
  const { t } = useTranslate();

  const labels: Record<PermissionModelScope, string> = {
    admin: t('permissions_item_admin'),
    'translations.view': t('permissions_item_translations_view'),
    'translations.edit': t('permissions_item_translations_edit'),
    'translations.suggest': t('permissions_item_translations_suggest'),
    'translation-suggestions.manage': t(
      'permissions_item_translations_suggestions_manage'
    ),
    'translation-suggestions.own-access': t(
      'permissions_item_translations_suggestions_own_access',
      'Delete own'
    ),
    'translation-comments.add': t('permissions_item_translations_comments_add'),
    'translation-comments.edit': t(
      'permissions_item_translations_comments_edit'
    ),
    'translation-comments.set-state': t(
      'permissions_item_translations_comments_set_state'
    ),
    'translations.state-edit': t('permissions_item_translations_state'),
    'screenshots.view': t('permissions_item_screenshots_view'),
    'screenshots.upload': t('permissions_item_screenshots_upload'),
    'screenshots.delete': t('permissions_item_screenshots_delete'),
    'keys.create': t('permissions_item_keys_create'),
    'keys.edit': t('permissions_item_keys_edit'),
    'keys.view': t('permissions_item_keys_view'),
    'keys.delete': t('permissions_item_keys_delete'),
    'project.edit': t('permissions_item_project_edit'),
    'members.view': t('permissions_item_members_view'),
    'members.edit': t('permissions_item_members_edit'),
    'languages.edit': t('permissions_item_languages_edit'),
    'activity.view': t('permissions_item_activity_view'),
    'activity-contributions.view': t(
      'permissions_item_activity_contributions_view',
      'View translation activity'
    ),
    'batch-jobs.view': t('permissions_item_batch_jobs_view'),
    'batch-jobs.cancel': t('permissions_item_batch_jobs_cancel'),
    'translations.batch-by-tm': t(
      'permissions_item_batch_jobs_batch_translate_by_tm'
    ),
    'translations.batch-machine': t(
      'permissions_item_batch_jobs_batch_translate_by_machine'
    ),
    'webhooks.manage': t('permissions_item_webhooks_manage'),
    'content-delivery.manage': t('permissions_item_content_delivery_manage'),
    'content-delivery.publish': t('permissions_item_content_delivery_publish'),
    'tasks.view': t('permissions_item_tasks_view'),
    'tasks.edit': t('permissions_item_tasks_edit'),
    'tasks.assigned-access': t('permissions_item_tasks_assigned_access'),
    'prompts.view': t('permissions_item_prompts_view'),
    'prompts.edit': t('permissions_item_prompts_edit'),
    'translation-labels.manage': t(
      'permissions_item_translation_labels_manage'
    ),
    'translation-labels.assign': t(
      'permissions_item_translation_labels_assign'
    ),
    'all.view': t('permissions_item_all_view'),
    'branch.management': t('permissions_item_branch_management'),
    'branch.protected-modify': t('permissions_item_branch_protected_modify'),
    'organization-quotas.view': t('permissions_item_organization_quotas_view'),
    'apps.manage': t('permissions_item_apps_manage', 'Manage apps'),
    'organization-members.view': t(
      'permissions_item_organization_members_view',
      'View organization members'
    ),
    'organization-members.manage': t(
      'permissions_item_organization_members_manage',
      'Manage organization members'
    ),
    'organization-usage.view': t(
      'permissions_item_organization_usage_view',
      'View organization usage'
    ),
    'organization-projects.create': t(
      'permissions_item_organization_projects_create',
      'Create projects'
    ),
    'organization-settings.manage': t(
      'permissions_item_organization_settings_manage',
      'Manage organization settings'
    ),
    'organization.delete': t(
      'permissions_item_organization_delete',
      'Delete organization'
    ),
    'organization-apps.manage': t(
      'permissions_item_organization_apps_manage',
      'Manage organization apps'
    ),
    'organization-slack.manage': t(
      'permissions_item_organization_slack_manage',
      'Manage Slack integration'
    ),
    'organization-ai.manage': t(
      'permissions_item_organization_ai_manage',
      'Manage AI settings'
    ),
    'organization-glossaries.manage': t(
      'permissions_item_organization_glossaries_manage',
      'Manage glossaries'
    ),
    'organization-glossary-terms.manage': t(
      'permissions_item_organization_glossary_terms_manage',
      'Manage glossary terms'
    ),
    'organization-translation-memory.view': t(
      'permissions_item_organization_translation_memory_view',
      'View translation memory'
    ),
    'organization-translation-memory.manage': t(
      'permissions_item_organization_translation_memory_manage',
      'Manage translation memory'
    ),
    'organization-translation-memory-entries.manage': t(
      'permissions_item_organization_translation_memory_entries_manage',
      'Manage translation memory entries'
    ),
    'organization-billing.view': t(
      'permissions_item_organization_billing_view',
      'View billing'
    ),
    'organization-billing.manage': t(
      'permissions_item_organization_billing_manage',
      'Manage billing'
    ),
  };

  return {
    getScopeTranslation: (scope: PermissionModelScope) =>
      labels[scope] ?? scope,
  };
};
