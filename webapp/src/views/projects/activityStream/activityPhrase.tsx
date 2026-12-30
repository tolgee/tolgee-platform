import { ReactElement } from 'react';
import { T } from '@tolgee/react';
import { ServiceType } from 'tg.hooks/useServiceName';
import { ProjectActivityModel } from 'tg.component/activity/types';
import {
  changesOf,
  languageOf,
  ModifiedEntity,
} from 'tg.component/activity/ActivityDetail/revisionEntities';

type Options = {
  actor: ReactElement;
  baseTag?: string;
  getServiceName: (service: ServiceType) => string;
};

export const getActivityPhrase = (
  data: ProjectActivityModel,
  { actor, baseTag, getServiceName }: Options
): ReactElement | undefined => {
  const translations = data.modifiedEntities?.Translation ?? [];
  const params = { actor };

  switch (data.type) {
    case 'CREATE_KEY':
      return <T keyName="activity_phrase_key_created" params={params} />;
    case 'KEY_NAME_EDIT':
      return <T keyName="activity_phrase_key_renamed" params={params} />;
    case 'KEY_TAGS_EDIT':
    case 'BATCH_TAG_KEYS':
    case 'BATCH_UNTAG_KEYS':
    case 'COMPLEX_TAG_OPERATION':
      return <T keyName="activity_phrase_key_tags" params={params} />;
    case 'NAMESPACE_EDIT':
    case 'BATCH_SET_KEYS_NAMESPACE':
      return <T keyName="activity_phrase_key_namespace" params={params} />;
    case 'COMPLEX_EDIT':
    case 'KEY_CHARACTER_LIMIT_EDIT':
      return <T keyName="activity_phrase_key_changed" params={params} />;
    case 'KEY_DELETE':
    case 'KEY_SOFT_DELETE':
    case 'KEY_HARD_DELETE':
    case 'BATCH_KEY_HARD_DELETE':
      return <T keyName="activity_phrase_key_deleted" params={params} />;
    case 'KEY_RESTORE':
    case 'BATCH_KEY_RESTORE':
      return <T keyName="activity_phrase_key_restored" params={params} />;

    case 'SET_TRANSLATIONS': {
      const isBase = translations.some(
        (e) => languageOf(e)?.tag === baseTag && changesOf(e).text
      );
      const texts = translations.map((e) => changesOf(e).text).filter(Boolean);
      if (texts.length && texts.every((text) => !text?.new)) {
        return (
          <T keyName="activity_phrase_translation_deleted" params={params} />
        );
      }
      if (isBase) {
        return <T keyName="activity_phrase_base_changed" params={params} />;
      }
      if (texts.length && texts.every((text) => !text?.old)) {
        return <T keyName="activity_phrase_translated" params={params} />;
      }
      return (
        <T keyName="activity_phrase_translation_changed" params={params} />
      );
    }
    case 'BATCH_CLEAR_TRANSLATIONS':
      return <T keyName="activity_phrase_cleared" params={params} />;
    case 'BATCH_COPY_TRANSLATIONS':
      return <T keyName="activity_phrase_copied" params={params} />;
    case 'SET_OUTDATED_FLAG':
      return single(newValues(translations, 'outdated')) === false ? (
        <T keyName="activity_phrase_outdated_removed" params={params} />
      ) : (
        <T keyName="activity_phrase_outdated" params={params} />
      );

    case 'SET_TRANSLATION_STATE':
    case 'BATCH_SET_TRANSLATION_STATE': {
      const state =
        data.type === 'BATCH_SET_TRANSLATION_STATE'
          ? data.params?.state
          : single(newValues(translations, 'state'));
      if (state === 'REVIEWED') {
        return <T keyName="activity_phrase_reviewed" params={params} />;
      }
      if (state === 'TRANSLATED') {
        return <T keyName="activity_phrase_unreviewed" params={params} />;
      }
      if (state === 'UNTRANSLATED') {
        return <T keyName="activity_phrase_untranslated" params={params} />;
      }
      return <T keyName="activity_phrase_state_changed" params={params} />;
    }

    case 'AUTO_TRANSLATE':
    case 'BATCH_MACHINE_TRANSLATE': {
      const provider = single(newValues(translations, 'mtProvider')) as
        | ServiceType
        | undefined;
      if (provider) {
        return (
          <T
            keyName="activity_phrase_translated_with"
            params={{ actor, provider: getServiceName(provider) }}
          />
        );
      }
      return <T keyName="activity_phrase_machine_translated" params={params} />;
    }
    case 'BATCH_PRE_TRANSLATE_BY_TM':
      return <T keyName="activity_phrase_pretranslated_tm" params={params} />;
    case 'DISMISS_AUTO_TRANSLATED_STATE':
      return <T keyName="activity_phrase_accepted_mt" params={params} />;

    case 'IMPORT':
      return <T keyName="activity_phrase_imported" params={params} />;

    case 'TRANSLATION_COMMENT_ADD':
      return <T keyName="activity_phrase_commented" params={params} />;
    case 'TRANSLATION_COMMENT_EDIT':
      return <T keyName="activity_phrase_comment_edited" params={params} />;
    case 'TRANSLATION_COMMENT_DELETE':
      return <T keyName="activity_phrase_comment_deleted" params={params} />;
    case 'TRANSLATION_COMMENT_SET_STATE':
      return single(
        newValues(data.modifiedEntities?.TranslationComment ?? [], 'state')
      ) === 'RESOLVED' ? (
        <T keyName="activity_phrase_comment_resolved" params={params} />
      ) : (
        <T keyName="activity_phrase_comment_unresolved" params={params} />
      );

    case 'CREATE_SUGGESTION':
      return <T keyName="activity_phrase_suggested" params={params} />;
    case 'ACCEPT_SUGGESTION':
      return (
        <T keyName="activity_phrase_suggestion_accepted" params={params} />
      );
    case 'DECLINE_SUGGESTION':
      return (
        <T keyName="activity_phrase_suggestion_declined" params={params} />
      );
    case 'SUGGESTION_SET_ACTIVE':
      return (
        <T keyName="activity_phrase_suggestion_reactivated" params={params} />
      );
    case 'DELETE_SUGGESTION':
      return <T keyName="activity_phrase_suggestion_deleted" params={params} />;

    case 'SCREENSHOT_ADD':
      return <T keyName="activity_phrase_screenshot_added" params={params} />;
    case 'SCREENSHOT_DELETE':
      return <T keyName="activity_phrase_screenshot_deleted" params={params} />;

    case 'TRANSLATION_LABEL_ASSIGN':
    case 'BATCH_ASSIGN_TRANSLATION_LABEL':
      return <T keyName="activity_phrase_labeled" params={params} />;
    case 'BATCH_UNASSIGN_TRANSLATION_LABEL':
      return <T keyName="activity_phrase_unlabeled" params={params} />;
    case 'TRANSLATION_LABEL_CREATE':
      return <T keyName="activity_phrase_label_created" params={params} />;
    case 'TRANSLATION_LABEL_UPDATE':
      return <T keyName="activity_phrase_label_updated" params={params} />;
    case 'TRANSLATION_LABEL_DELETE':
      return <T keyName="activity_phrase_label_deleted" params={params} />;

    case 'TASK_CREATE':
    case 'TASKS_CREATE':
      return <T keyName="activity_phrase_task_created" params={params} />;
    case 'ORDER_TRANSLATION':
      return (
        <T keyName="activity_phrase_translation_ordered" params={params} />
      );
    case 'TASK_UPDATE':
    case 'TASK_KEYS_UPDATE':
      return <T keyName="activity_phrase_task_updated" params={params} />;
    case 'TASK_FINISH':
      return <T keyName="activity_phrase_task_finished" params={params} />;
    case 'TASK_CLOSE':
      return <T keyName="activity_phrase_task_closed" params={params} />;
    case 'TASK_REOPEN':
      return <T keyName="activity_phrase_task_reopened" params={params} />;

    case 'CREATE_LANGUAGE':
      return <T keyName="activity_phrase_language_added" params={params} />;
    case 'EDIT_LANGUAGE':
      return <T keyName="activity_phrase_language_changed" params={params} />;
    case 'DELETE_LANGUAGE':
      return <T keyName="activity_phrase_language_deleted" params={params} />;

    case 'CREATE_PROJECT':
      return <T keyName="activity_phrase_project_created" params={params} />;
    case 'EDIT_PROJECT':
      switch (changesOf(data.modifiedEntities?.Project?.[0]).public?.new) {
        case true:
          return <T keyName="activity_phrase_project_opened" params={params} />;
        case false:
          return <T keyName="activity_phrase_project_closed" params={params} />;
      }
      return <T keyName="activity_phrase_project_changed" params={params} />;

    case 'WEBHOOK_CONFIG_CREATE':
      return <T keyName="activity_phrase_webhook_created" params={params} />;
    case 'WEBHOOK_CONFIG_UPDATE':
      return <T keyName="activity_phrase_webhook_changed" params={params} />;
    case 'WEBHOOK_CONFIG_DELETE':
      return <T keyName="activity_phrase_webhook_deleted" params={params} />;

    case 'CONTENT_DELIVERY_CONFIG_CREATE':
      return <T keyName="activity_phrase_cd_created" params={params} />;
    case 'CONTENT_DELIVERY_CONFIG_UPDATE':
      return <T keyName="activity_phrase_cd_changed" params={params} />;
    case 'CONTENT_DELIVERY_CONFIG_DELETE':
      return <T keyName="activity_phrase_cd_deleted" params={params} />;
    case 'CONTENT_STORAGE_CREATE':
      return <T keyName="activity_phrase_storage_created" params={params} />;
    case 'CONTENT_STORAGE_UPDATE':
      return <T keyName="activity_phrase_storage_changed" params={params} />;
    case 'CONTENT_STORAGE_DELETE':
      return <T keyName="activity_phrase_storage_deleted" params={params} />;

    case 'TRANSLATION_MEMORY_ASSIGN_PROJECT':
      return <T keyName="activity_phrase_tm_assigned" params={params} />;
    case 'TRANSLATION_MEMORY_UNASSIGN_PROJECT':
      return <T keyName="activity_phrase_tm_unassigned" params={params} />;
    case 'TRANSLATION_MEMORY_UPDATE_PROJECT_CONFIG':
      return <T keyName="activity_phrase_tm_changed" params={params} />;

    case 'AI_PROMPT_CREATE':
      return <T keyName="activity_phrase_prompt_created" params={params} />;
    case 'AI_PROMPT_UPDATE':
      return <T keyName="activity_phrase_prompt_changed" params={params} />;
    case 'AI_PROMPT_DELETE':
      return <T keyName="activity_phrase_prompt_deleted" params={params} />;

    case 'AI_REVIEW':
      return <T keyName="activity_phrase_ai_reviewed" params={params} />;
    case 'AI_REVIEW_DEMOTION':
      return <T keyName="activity_phrase_ai_review_cleanup" params={params} />;
    case 'AI_REVIEW_ENABLED_UPDATE':
      return <T keyName="activity_phrase_ai_review_enabled" params={params} />;
    case 'AI_REVIEW_SETTINGS_UPDATE':
      return <T keyName="activity_phrase_ai_review_settings" params={params} />;
    case 'AI_REVIEW_RULE_CREATE':
      return <T keyName="activity_phrase_ai_rule_created" params={params} />;
    case 'AI_REVIEW_RULE_UPDATE':
      return <T keyName="activity_phrase_ai_rule_changed" params={params} />;
    case 'AI_REVIEW_RULE_DELETE':
      return <T keyName="activity_phrase_ai_rule_deleted" params={params} />;

    case 'BRANCH_CREATE':
      return <T keyName="activity_phrase_branch_created" params={params} />;
    case 'BRANCH_RENAME':
      return <T keyName="activity_phrase_branch_renamed" params={params} />;
    case 'BRANCH_DELETE':
      return <T keyName="activity_phrase_branch_deleted" params={params} />;
    case 'BRANCH_PROTECTION_CHANGE':
      return <T keyName="activity_phrase_branch_protection" params={params} />;
    case 'BRANCH_MERGE':
      return <T keyName="activity_phrase_branch_merged" params={params} />;

    case 'QA_ISSUE_IGNORE':
      return <T keyName="activity_phrase_qa_ignored" params={params} />;
    case 'QA_ISSUE_UNIGNORE':
      return <T keyName="activity_phrase_qa_unignored" params={params} />;
  }
  return undefined;
};

const newValues = (entities: ModifiedEntity[], field: string) =>
  new Set(entities.map((e) => changesOf(e)[field]?.new));

const single = <T,>(values: Set<T>) =>
  values.size === 1 ? [...values][0] : undefined;
