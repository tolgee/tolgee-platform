import { useTranslate } from '@tolgee/react';
import { PermissionModelScope } from 'tg.component/PermissionsSettings/types';

// Not the permission-settings `permissions_item_*` fragments ("Edit"): those only make
// sense under their group heading and collapse into "Edit / View / View" in a chip.
export const useAppScopeLabels = () => {
  const { t } = useTranslate();

  const labels: Record<PermissionModelScope, string> = {
    admin: t('app_scope_label_admin', 'Administer project'),
    'translations.view': t(
      'app_scope_label_translations_view',
      'View translations'
    ),
    'translations.edit': t(
      'app_scope_label_translations_edit',
      'Edit translations'
    ),
    'translations.suggest': t(
      'app_scope_label_translations_suggest',
      'Suggest translations'
    ),
    'translation-suggestions.manage': t(
      'app_scope_label_translation_suggestions_manage',
      'Manage translation suggestions'
    ),
    'translation-comments.add': t(
      'app_scope_label_translation_comments_add',
      'Add translation comments'
    ),
    'translation-comments.edit': t(
      'app_scope_label_translation_comments_edit',
      'Edit translation comments'
    ),
    'translation-comments.set-state': t(
      'app_scope_label_translation_comments_set_state',
      'Resolve translation comments'
    ),
    'translations.state-edit': t(
      'app_scope_label_translations_state_edit',
      'Change translation states'
    ),
    'screenshots.view': t(
      'app_scope_label_screenshots_view',
      'View screenshots'
    ),
    'screenshots.upload': t(
      'app_scope_label_screenshots_upload',
      'Upload screenshots'
    ),
    'screenshots.delete': t(
      'app_scope_label_screenshots_delete',
      'Delete screenshots'
    ),
    'keys.create': t('app_scope_label_keys_create', 'Create keys'),
    'keys.edit': t('app_scope_label_keys_edit', 'Edit keys'),
    'keys.view': t('app_scope_label_keys_view', 'View keys'),
    'keys.delete': t('app_scope_label_keys_delete', 'Delete keys'),
    'project.edit': t('app_scope_label_project_edit', 'Edit project settings'),
    'members.view': t('app_scope_label_members_view', 'View members'),
    'members.edit': t('app_scope_label_members_edit', 'Manage members'),
    'languages.edit': t('app_scope_label_languages_edit', 'Manage languages'),
    'activity.view': t('app_scope_label_activity_view', 'View activity'),
    'batch-jobs.view': t('app_scope_label_batch_jobs_view', 'View batch jobs'),
    'batch-jobs.cancel': t(
      'app_scope_label_batch_jobs_cancel',
      'Cancel batch jobs'
    ),
    'translations.batch-by-tm': t(
      'app_scope_label_translations_batch_by_tm',
      'Batch translate by translation memory'
    ),
    'translations.batch-machine': t(
      'app_scope_label_translations_batch_machine',
      'Batch translate by machine translation'
    ),
    'webhooks.manage': t('app_scope_label_webhooks_manage', 'Manage webhooks'),
    'content-delivery.manage': t(
      'app_scope_label_content_delivery_manage',
      'Manage content delivery'
    ),
    'content-delivery.publish': t(
      'app_scope_label_content_delivery_publish',
      'Publish content delivery'
    ),
    'tasks.view': t('app_scope_label_tasks_view', 'View tasks'),
    'tasks.edit': t('app_scope_label_tasks_edit', 'Edit tasks'),
    'prompts.view': t('app_scope_label_prompts_view', 'View prompts'),
    'prompts.edit': t('app_scope_label_prompts_edit', 'Edit prompts'),
    'translation-labels.manage': t(
      'app_scope_label_translation_labels_manage',
      'Manage labels'
    ),
    'translation-labels.assign': t(
      'app_scope_label_translation_labels_assign',
      'Assign labels'
    ),
    'all.view': t('app_scope_label_all_view', 'View everything'),
    'branch.management': t(
      'app_scope_label_branch_management',
      'Manage branches'
    ),
    'branch.protected-modify': t(
      'app_scope_label_branch_protected_modify',
      'Modify protected branches'
    ),
    'organization-quotas.view': t(
      'app_scope_label_organization_quotas_view',
      'View organization quotas'
    ),
    'translation-suggestions.own-access': t(
      'app_scope_label_translation_suggestions_own_access',
      'Manage own suggestions'
    ),
    'activity-contributions.view': t(
      'app_scope_label_activity_contributions_view',
      'View translation activity'
    ),
    'tasks.assigned-access': t(
      'app_scope_label_tasks_assigned_access',
      'Access assigned tasks'
    ),
    'apps.manage': t('app_scope_label_apps_manage', 'Manage apps'),
    'organization-members.view': t(
      'app_scope_label_organization_members_view',
      'View organization members'
    ),
    'organization-members.manage': t(
      'app_scope_label_organization_members_manage',
      'Manage organization members'
    ),
    'organization-usage.view': t(
      'app_scope_label_organization_usage_view',
      'View organization usage'
    ),
    'organization-projects.create': t(
      'app_scope_label_organization_projects_create',
      'Create projects'
    ),
    'organization-settings.manage': t(
      'app_scope_label_organization_settings_manage',
      'Manage organization settings'
    ),
    'organization.delete': t(
      'app_scope_label_organization_delete',
      'Delete organization'
    ),
    'organization-apps.manage': t(
      'app_scope_label_organization_apps_manage',
      'Manage organization apps'
    ),
    'organization-slack.manage': t(
      'app_scope_label_organization_slack_manage',
      'Manage Slack integration'
    ),
    'organization-ai.manage': t(
      'app_scope_label_organization_ai_manage',
      'Manage AI settings'
    ),
    'organization-glossaries.manage': t(
      'app_scope_label_organization_glossaries_manage',
      'Manage glossaries'
    ),
    'organization-glossary-terms.manage': t(
      'app_scope_label_organization_glossary_terms_manage',
      'Manage glossary terms'
    ),
    'organization-translation-memory.view': t(
      'app_scope_label_organization_translation_memory_view',
      'View translation memory'
    ),
    'organization-translation-memory.manage': t(
      'app_scope_label_organization_translation_memory_manage',
      'Manage translation memory'
    ),
    'organization-translation-memory-entries.manage': t(
      'app_scope_label_organization_translation_memory_entries_manage',
      'Manage translation memory entries'
    ),
    'organization-billing.view': t(
      'app_scope_label_organization_billing_view',
      'View billing'
    ),
    'organization-billing.manage': t(
      'app_scope_label_organization_billing_manage',
      'Manage billing'
    ),
  };

  return {
    getScopeLabel: (scope: string) =>
      labels[scope as PermissionModelScope] ?? scope,
  };
};
