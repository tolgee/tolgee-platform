import { useTranslate } from '@tolgee/react';

import { components } from 'tg.service/apiSchema.generated';

export type SkipReason =
  keyof components['schemas']['AiReviewRunPreviewModel']['skipped'];

export const useAiReviewSkipReasonLabel = () => {
  const { t } = useTranslate();

  function skipReasonLabel(reason: SkipReason, count: number) {
    const params = { count };
    switch (reason) {
      case 'ALREADY_HAS_RESULT':
        return t('ai_review_run_skip_already_has_result', params);
      case 'ALREADY_QUEUED':
        return t('ai_review_run_skip_already_queued', params);
      case 'OVERRIDDEN':
        return t('ai_review_run_skip_overridden', params);
      case 'HUMAN_REVIEWED':
        return t('ai_review_run_skip_human_reviewed', params);
      case 'NO_RULE':
        return t('ai_review_run_skip_no_rule', params);
      case 'NEVER':
        return t('ai_review_run_skip_never', params);
      case 'OPEN_QA_ISSUES':
        return t('ai_review_run_skip_open_qa_issues', params);
      case 'OUTDATED':
        return t('ai_review_run_skip_outdated', params);
      case 'EMPTY':
        return t('ai_review_run_skip_empty', params);
      case 'NO_PERMISSION':
        return t('ai_review_run_skip_no_permission', params);
      default:
        return `${reason}: ${count}`;
    }
  }

  return { skipReasonLabel };
};
