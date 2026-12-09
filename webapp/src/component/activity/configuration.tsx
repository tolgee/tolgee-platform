import { T } from '@tolgee/react';
import { ActivityOptions, ActivityTypeEnum } from './types';
import { BranchNameChipNode } from 'tg.component/branching/BranchNameChip';
import { MonospaceChip } from 'tg.component/common/chips/MonospaceChip';
import { PullRequestTextLink } from 'tg.component/PullRequestTextLink';

export const actionsConfiguration: Partial<
  Record<ActivityTypeEnum, ActivityOptions>
> = {
  CREATE_PROJECT: {
    label(params) {
      return <T keyName="activity_create_project" params={params} />;
    },
  },
  SET_TRANSLATIONS: {
    label(params) {
      return <T keyName="activity_set_translation" params={params} />;
    },
    entities: { Translation: true },
  },
  DISMISS_AUTO_TRANSLATED_STATE: {
    label(params) {
      return (
        <T keyName="activity_dismiss_auto_translated_state" params={params} />
      );
    },
    entities: { Translation: true },
  },
  SET_TRANSLATION_STATE: {
    label(params) {
      return <T keyName="activity_set_translation_state" params={params} />;
    },
    entities: { Translation: true },
  },
  SET_OUTDATED_FLAG: {
    label(params) {
      return <T keyName="activity_set_outdated_flag" params={params} />;
    },
    entities: { Translation: true },
  },
  KEY_DELETE: {
    label(params) {
      return <T keyName="activity_key_delete" params={params} />;
    },
    entities: { Key: [] },
    titleReferences: [],
  },
  KEY_SOFT_DELETE: {
    label(params) {
      return <T keyName="activity_key_soft_delete" params={params} />;
    },
    entities: { Key: [] },
    titleReferences: [],
  },
  KEY_RESTORE: {
    label(params) {
      return <T keyName="activity_key_restore" params={params} />;
    },
    entities: { Key: [] },
  },
  KEY_HARD_DELETE: {
    label(params) {
      return <T keyName="activity_key_hard_delete" params={params} />;
    },
    entities: { Key: [] },
    titleReferences: [],
  },
  BATCH_KEY_RESTORE: {
    label(params) {
      return <T keyName="activity_batch_key_restore" params={params} />;
    },
    entities: { Params: true },
  },
  BATCH_KEY_HARD_DELETE: {
    label(params) {
      return <T keyName="activity_batch_key_hard_delete" params={params} />;
    },
    entities: { Params: true },
  },
  KEY_NAME_EDIT: {
    label(params) {
      return <T keyName="activity_key_name_edit" params={params} />;
    },
    entities: { Key: ['name'] },
  },
  CREATE_KEY: {
    label(params) {
      return <T keyName="activity_create_key" params={params} />;
    },
    entities: {
      Translation: ['text', 'autoTranslation'],
      KeyMeta: true,
      Key: [],
    },
  },
  COMPLEX_EDIT: {
    label(params) {
      return <T keyName="activity_complex_edit" params={params} />;
    },
    entities: {
      Translation: true,
      Key: ['name', 'namespace', 'maxCharLimit'],
      Screenshot: true,
    },
  },
  DELETE_LANGUAGE: {
    label(params) {
      return <T keyName="activity_delete_language" params={params} />;
    },
    entities: { Language: [] },
  },
  EDIT_LANGUAGE: {
    label(params) {
      return <T keyName="activity_edit_language" params={params} />;
    },
    entities: { Language: true },
  },
  CREATE_LANGUAGE: {
    label(params) {
      return <T keyName="activity_create_language" params={params} />;
    },
    entities: { Language: [] },
  },
  SCREENSHOT_ADD: {
    label(params) {
      return <T keyName="activity_screenshot_add" params={params} />;
    },
    entities: { Screenshot: [] },
  },
  SCREENSHOT_DELETE: {
    label(params) {
      return <T keyName="activity_screenshot_delete" params={params} />;
    },
    entities: { Screenshot: [] },
  },
  TRANSLATION_COMMENT_ADD: {
    label(params) {
      return <T keyName="activity_translation_comment_add" params={params} />;
    },
    entities: { TranslationComment: ['text'] },
  },
  TRANSLATION_COMMENT_EDIT: {
    label(params) {
      return (
        <T
          keyName="activity_translation_comment_edit"
          defaultValue="Comment edited"
          params={params}
        />
      );
    },
    entities: { TranslationComment: ['text'] },
  },
  TRANSLATION_COMMENT_SET_STATE: {
    label(params) {
      return (
        <T keyName="activity_translation_comment_set_state" params={params} />
      );
    },
    entities: { TranslationComment: true },
    titleReferences: ['key'],
  },
  TRANSLATION_COMMENT_DELETE: {
    label(params) {
      return (
        <T keyName="activity_translation_comment_delete" params={params} />
      );
    },
    entities: { TranslationComment: ['text'] },
  },
  IMPORT: {
    label(params) {
      return <T keyName="activity_import" params={params} />;
    },
  },
  KEY_TAGS_EDIT: {
    label(params) {
      return <T keyName="activity_key_tags_edit" params={params} />;
    },
    entities: { KeyMeta: true },
  },
  KEY_CHARACTER_LIMIT_EDIT: {
    label(params) {
      return <T keyName="activity_key_character_limit_edit" params={params} />;
    },
    entities: { Key: ['maxCharLimit'] },
  },
  TRANSLATION_HISTORY_ADD: {
    label(params) {
      return <T keyName="activity_translation_history_add" params={params} />;
    },
  },
  TRANSLATION_HISTORY_MODIFY: {
    label(params) {
      return (
        <T keyName="activity_translation_history_modify" params={params} />
      );
    },
  },
  EDIT_PROJECT: {
    label(params) {
      return <T keyName="activity_edit_project" params={params} />;
    },
    title(data) {
      const isPublic: unknown =
        data.modifiedEntities?.Project?.[0]?.modifications?.public?.new;
      if (isPublic === true) {
        return (
          <T
            keyName="activity_project_opened"
            defaultValue="Project opened to community translation"
          />
        );
      }
      if (isPublic === false) {
        return (
          <T
            keyName="activity_project_closed"
            defaultValue="Project closed to community translation"
          />
        );
      }
      return undefined;
    },
    entities: { Project: ['name'] },
  },
  NAMESPACE_EDIT: {
    label(params) {
      return <T keyName="activity_edit_namespace" params={params} />;
    },
    entities: { Namespace: true },
  },
  BATCH_PRE_TRANSLATE_BY_TM: {
    label(params) {
      return (
        <T
          keyName="activity_batch_operation_pre_translate_by_tm"
          params={params}
        />
      );
    },
    entities: { Params: true },
  },
  BATCH_MACHINE_TRANSLATE: {
    label(params) {
      return (
        <T
          keyName="activity_batch_operation_machine_translate"
          params={params}
        />
      );
    },
    entities: { Params: true },
  },
  BATCH_SET_TRANSLATION_STATE: {
    label(params) {
      return (
        <T
          keyName="activity_batch_operation_set_translation_state"
          params={params}
        />
      );
    },
    entities: { Params: true },
    compactFieldCount: 2,
  },
  BATCH_COPY_TRANSLATIONS: {
    label(params) {
      return (
        <T
          keyName="activity_batch_operation_copy_translations"
          params={params}
        />
      );
    },
    entities: { Params: ['targetLanguageIds'] },
  },
  BATCH_CLEAR_TRANSLATIONS: {
    label(params) {
      return (
        <T
          keyName="activity_batch_operation_clear_translations"
          params={params}
        />
      );
    },
    entities: { Params: true },
  },
  BATCH_TAG_KEYS: {
    label(params) {
      return <T keyName="activity_batch_operation_tag_keys" params={params} />;
    },
    entities: { Params: true },
  },
  BATCH_UNTAG_KEYS: {
    label(params) {
      return (
        <T keyName="activity_batch_operation_untag_keys" params={params} />
      );
    },
    entities: { Params: true },
  },
  BATCH_SET_KEYS_NAMESPACE: {
    label(params) {
      return (
        <T
          keyName="activity_batch_operation_set_keys_namespace"
          params={params}
        />
      );
    },
    entities: { Params: true },
  },
  AUTO_TRANSLATE: {
    label(params) {
      return (
        <T keyName="activity_batch_operation_auto_translate" params={params} />
      );
    },
  },
  AI_REVIEW: {
    label(params) {
      return (
        <T
          keyName="activity_ai_review"
          defaultValue="{TranslationCount, plural, one {AI reviewed # translation} other {AI reviewed # translations}}"
          params={params}
        />
      );
    },
    entities: { Params: true },
  },
  AI_REVIEW_DEMOTION: {
    label(params) {
      return (
        <T
          keyName="activity_ai_review_demotion"
          defaultValue="AI review cleanup"
          params={params}
        />
      );
    },
    entities: { Params: true },
  },
  AI_PROMPT_CREATE: {
    label(params) {
      return (
        <T
          keyName="activity_ai_prompt_create"
          defaultValue="Created AI prompt"
          params={params}
        />
      );
    },
    entities: { Prompt: [] },
  },
  AI_PROMPT_UPDATE: {
    label(params) {
      return (
        <T
          keyName="activity_ai_prompt_update"
          defaultValue="Updated AI prompt"
          params={params}
        />
      );
    },
    entities: { Prompt: [] },
  },
  AI_PROMPT_DELETE: {
    label(params) {
      return (
        <T
          keyName="activity_ai_prompt_delete"
          defaultValue="Deleted AI prompt"
          params={params}
        />
      );
    },
    entities: { Prompt: [] },
  },
  AI_REVIEW_RULE_CREATE: {
    label(params) {
      return (
        <T
          keyName="activity_ai_review_rule_create"
          defaultValue="Created AI review rule"
          params={params}
        />
      );
    },
    entities: {
      AiReviewRule: [],
    },
  },
  AI_REVIEW_RULE_UPDATE: {
    label(params) {
      return (
        <T
          keyName="activity_ai_review_rule_update"
          defaultValue="Updated AI review rule"
          params={params}
        />
      );
    },
    entities: {
      AiReviewRule: [],
    },
  },
  AI_REVIEW_RULE_DELETE: {
    label(params) {
      return (
        <T
          keyName="activity_ai_review_rule_delete"
          defaultValue="Deleted AI review rule"
          params={params}
        />
      );
    },
    entities: {
      AiReviewRule: [],
    },
  },
  AI_REVIEW_SETTINGS_UPDATE: {
    label(params) {
      return (
        <T
          keyName="activity_ai_review_settings_update"
          defaultValue="Updated AI review source change settings"
          params={params}
        />
      );
    },
    entities: {
      Project: [
        'aiApprovedSourceChangeAction',
        'humanEditedSourceChangeAction',
        'humanReviewedSourceChangeAction',
      ],
    },
  },
  AI_REVIEW_ENABLED_UPDATE: {
    label(params) {
      return (
        <T
          keyName="activity_ai_review_enabled_update"
          defaultValue="Turned AI review on or off"
          params={params}
        />
      );
    },
    entities: {
      Project: ['useAiReview'],
    },
  },
  CONTENT_DELIVERY_CONFIG_CREATE: {
    label(params) {
      return (
        <T keyName="activity_content_delivery_config_create" params={params} />
      );
    },
    entities: {
      ContentDeliveryConfig: [],
    },
  },
  CONTENT_DELIVERY_CONFIG_UPDATE: {
    label(params) {
      return (
        <T keyName="activity_content_delivery_config_update" params={params} />
      );
    },
    entities: {
      ContentDeliveryConfig: [],
    },
  },
  CONTENT_DELIVERY_CONFIG_DELETE: {
    label(params) {
      return (
        <T keyName="activity_content_delivery_config_delete" params={params} />
      );
    },
    entities: {
      ContentDeliveryConfig: [],
    },
  },
  CONTENT_STORAGE_CREATE: {
    label(params) {
      return <T keyName="activity_content_storage_create" params={params} />;
    },
    entities: {
      ContentStorage: [],
    },
  },
  CONTENT_STORAGE_UPDATE: {
    label(params) {
      return <T keyName="activity_content_storage_update" params={params} />;
    },
    entities: {
      ContentStorage: [],
    },
  },
  CONTENT_STORAGE_DELETE: {
    label(params) {
      return <T keyName="activity_content_storage_delete" params={params} />;
    },
    entities: {
      ContentStorage: [],
    },
  },
  WEBHOOK_CONFIG_CREATE: {
    label(params) {
      return <T keyName="activity_webhook_config_create" params={params} />;
    },
    entities: {
      WebhookConfig: [],
    },
  },
  WEBHOOK_CONFIG_UPDATE: {
    label(params) {
      return <T keyName="activity_webhook_config_update" params={params} />;
    },
    entities: {
      WebhookConfig: [],
    },
  },
  WEBHOOK_CONFIG_DELETE: {
    label(params) {
      return <T keyName="activity_webhook_config_delete" params={params} />;
    },
    entities: {
      WebhookConfig: [],
    },
  },
  GIT_PULL_REQUEST_MERGED: {
    label(params) {
      return (
        <T
          keyName="activity_git_pull_request_merged"
          defaultValue="Pushed {count, plural, one {# translation} other {# translations}} in PR <link>{pullRequest}</link>"
          params={{
            ...params,
            pullRequest: `#${params?.number}`,
            link: <PullRequestTextLink href={String(params?.url)} />,
          }}
        />
      );
    },
    description(data) {
      const target = data.params as { repository: string; branch: string };
      return (
        <div>
          <MonospaceChip>{`${target.repository}:${target.branch}`}</MonospaceChip>
        </div>
      );
    },
    entities: {
      GitRepositoryConnection: [],
    },
  },
  GIT_REPOSITORY_CONNECT: {
    label(params) {
      return (
        <T
          keyName="activity_git_repository_connect"
          defaultValue="Connected Git repository"
          params={params}
        />
      );
    },
    entities: {
      GitRepositoryConnection: [],
    },
  },
  GIT_REPOSITORY_EDIT: {
    label(params) {
      return (
        <T
          keyName="activity_git_repository_edit"
          defaultValue="Edited Git repository"
          params={params}
        />
      );
    },
    entities: {
      GitRepositoryConnection: [],
    },
  },
  GIT_REPOSITORY_DISCONNECT: {
    label(params) {
      return (
        <T
          keyName="activity_git_repository_disconnect"
          defaultValue="Disconnected Git repository"
          params={params}
        />
      );
    },
    entities: {
      GitRepositoryConnection: [],
    },
  },
  COMPLEX_TAG_OPERATION: {
    label(params) {
      return <T keyName="activity_complex_tag_operation" params={params} />;
    },
  },
  TASK_CREATE: {
    label() {
      return <T keyName="activity_task_create" />;
    },
    entities: {
      Task: true,
    },
  },
  TASKS_CREATE: {
    label() {
      return <T keyName="activity_tasks_create" />;
    },
    entities: {
      Task: true,
    },
  },
  TASK_UPDATE: {
    label() {
      return <T keyName="activity_task_update" />;
    },
    entities: {
      Task: true,
    },
  },
  TASK_FINISH: {
    label() {
      return <T keyName="activity_task_finish" />;
    },
    entities: {
      Task: [],
    },
  },
  TASK_CLOSE: {
    label() {
      return <T keyName="activity_task_close" />;
    },
    entities: {
      Task: [],
    },
  },
  TASK_REOPEN: {
    label() {
      return <T keyName="activity_task_reopen" />;
    },
    entities: {
      Task: [],
    },
  },
  TASK_KEYS_UPDATE: {
    label() {
      return <T keyName="activity_task_keys_update" />;
    },
    entities: {
      Task: [],
    },
  },
  ORDER_TRANSLATION: {
    label() {
      return <T keyName="activity_order_translation" />;
    },
    entities: {
      Task: true,
    },
  },
  TRANSLATION_LABEL_ASSIGN: {
    label(params) {
      return <T keyName="activity_translation_labels_edit" params={params} />;
    },
    entities: {
      Translation: true,
    },
  },
  TRANSLATION_LABEL_CREATE: {
    label(params) {
      return <T keyName="activity_translation_label_create" params={params} />;
    },
    entities: {
      Label: true,
    },
  },
  TRANSLATION_LABEL_UPDATE: {
    label(params) {
      return <T keyName="activity_translation_label_update" params={params} />;
    },
    entities: {
      Label: true,
    },
  },
  TRANSLATION_LABEL_DELETE: {
    label(params) {
      return <T keyName="activity_translation_label_delete" params={params} />;
    },
    entities: {
      Label: true,
    },
  },
  BATCH_ASSIGN_TRANSLATION_LABEL: {
    label(params) {
      return (
        <T
          keyName="activity_batch_operation_assign_translation_label"
          params={params}
        />
      );
    },
    entities: { Params: true },
  },
  BATCH_UNASSIGN_TRANSLATION_LABEL: {
    label(params) {
      return (
        <T
          keyName="activity_batch_operation_unassign_translation_label"
          params={params}
        />
      );
    },
    entities: { Params: true },
  },
  CREATE_SUGGESTION: {
    label(params) {
      return <T keyName="activity_create_suggestion" params={params} />;
    },
    entities: {
      TranslationSuggestion: true,
    },
    description(data) {
      const translation =
        data.modifiedEntities?.TranslationSuggestion?.[0]?.modifications
          ?.translation?.new;
      return typeof translation === 'string' ? translation : undefined;
    },
  },
  ACCEPT_SUGGESTION: {
    label(params) {
      return <T keyName="activity_accept_suggestion" params={params} />;
    },
    entities: {
      TranslationSuggestion: true,
      Translation: true,
    },
    description(data) {
      return data.modifiedEntities?.TranslationSuggestion?.[0]?.description
        ?.translation as any as string;
    },
  },
  DECLINE_SUGGESTION: {
    label(params) {
      return <T keyName="activity_decline_suggestion" params={params} />;
    },
    entities: {
      TranslationSuggestion: true,
    },
    description(data) {
      return data.modifiedEntities?.TranslationSuggestion?.[0]?.description
        ?.translation as any as string;
    },
  },
  DELETE_SUGGESTION: {
    label(params) {
      return <T keyName="activity_delete_suggestion" params={params} />;
    },
    entities: {
      TranslationSuggestion: true,
    },
    description(data) {
      return data.modifiedEntities?.TranslationSuggestion?.[0]?.description
        ?.translation as any as string;
    },
  },
  SUGGESTION_SET_ACTIVE: {
    label(params) {
      return <T keyName="activity_suggestions_set_active" params={params} />;
    },
    entities: {
      TranslationSuggestion: true,
    },
    description(data) {
      return data.modifiedEntities?.TranslationSuggestion?.[0]?.description
        ?.translation as any as string;
    },
  },
  QA_ISSUE_IGNORE: {
    label(params) {
      return <T keyName="activity_qa_issue_ignore" params={params} />;
    },
    entities: { TranslationQaIssue: ['state'] },
    titleReferences: ['key'],
  },
  QA_ISSUE_UNIGNORE: {
    label(params) {
      return <T keyName="activity_qa_issue_unignore" params={params} />;
    },
    entities: { TranslationQaIssue: ['state'] },
    titleReferences: ['key'],
  },
  BRANCH_CREATE: {
    label(params) {
      return <T keyName="activity_branch_create" params={params} />;
    },
    entities: {
      Branch: [],
    },
  },
  BRANCH_RENAME: {
    label(params) {
      return <T keyName="activity_branch_rename" params={params} />;
    },
    entities: {
      Branch: ['name'],
    },
  },
  BRANCH_DELETE: {
    label(params) {
      return <T keyName="activity_branch_delete" params={params} />;
    },
    entities: {
      Branch: [],
    },
  },
  BRANCH_PROTECTION_CHANGE: {
    label(params) {
      return <T keyName="activity_branch_protection_change" params={params} />;
    },
    entities: {
      Branch: ['isProtected'],
    },
  },
  BRANCH_MERGE: {
    label(params) {
      return (
        <T
          keyName="activity_branch_merge"
          params={{ ...params, branch: <BranchNameChipNode size={'small'} /> }}
        />
      );
    },
    entities: {
      Branch: [],
    },
  },
};
