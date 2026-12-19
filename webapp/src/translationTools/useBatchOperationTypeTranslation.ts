import { useTranslate } from '@tolgee/react';
import { components } from 'tg.service/apiSchema.generated';

type BatchJobType = components['schemas']['BatchJobModel']['type'];

export function useBatchOperationTypeTranslate() {
  const { t } = useTranslate();

  return (type: BatchJobType) => {
    switch (type) {
      case 'DELETE_KEYS':
        return t('batch_operation_type_moving_keys_to_trash');
      case 'MACHINE_TRANSLATE':
        return t('batch_operation_type_machine_translation');
      case 'DOCUMENT_AI_TRANSLATE':
        return t('batch_operation_type_document_ai_translate');
      case 'AI_PLAYGROUND_TRANSLATE':
        return t('batch_operation_type_ai_playground_translate');
      case 'AI_PLAYGROUND_REVIEW':
        return t('batch_operation_type_ai_playground_review');
      case 'PRE_TRANSLATE_BT_TM':
        return t('batch_operation_type_machine_pre_translate_by_tm');
      case 'COPY_TRANSLATIONS':
        return t('batch_operation_type_copy_translations');
      case 'CLEAR_TRANSLATIONS':
        return t('batch_operation_type_clear_translations');
      case 'SET_TRANSLATIONS_STATE':
        return t('batch_operation_type_set_translations_state');
      case 'SET_KEYS_NAMESPACE':
        return t('batch_operation_type_set_keys_namespace');
      case 'TAG_KEYS':
        return t('batch_operation_type_tag_keys');
      case 'UNTAG_KEYS':
        return t('batch_operation_type_untag_keys');
      case 'AUTO_TRANSLATE':
        return t('batch_operation_type_auto_translate');
      case 'AUTOMATION':
        return t('batch_operation_type_automation');
      case 'ASSIGN_TRANSLATION_LABEL':
        return t('batch_operation_type_assign_translation_label');
      case 'UNASSIGN_TRANSLATION_LABEL':
        return t('batch_operation_type_unassign_translation_label');
      case 'RESTORE_KEYS':
        return t('batch_operation_type_restore_keys');
      case 'HARD_DELETE_KEYS':
        return t('batch_operation_type_hard_delete_keys');
      case 'QA_CHECK':
        return t('batch_operation_type_qa_check');
      case 'AI_REVIEW':
        return t('batch_operation_type_ai_review');
      case 'AI_REVIEW_DEMOTION':
        return t('batch_operation_type_ai_review_demotion');
      default:
        return type;
    }
  };
}
