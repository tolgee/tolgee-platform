import { useTranslate } from '@tolgee/react';

import { components } from 'tg.service/apiSchema.generated';

type AiReviewStatus =
  components['schemas']['TranslationAiReviewSummaryModel']['status'];
type FailureReason = NonNullable<
  components['schemas']['TranslationAiReviewModel']['failureReason']
>;

export const useAiReviewStatusLabels = () => {
  const { t } = useTranslate();

  function statusLabel(status: AiReviewStatus) {
    switch (status) {
      case 'APPROVED':
        return t('ai_review_popover_status_approved');
      case 'BELOW_THRESHOLD':
        return t('ai_review_popover_status_below');
      case 'SCORE_ONLY_PASS':
      case 'SCORE_ONLY_FAIL':
        return t('ai_review_popover_status_score_only');
      case 'FAILED':
        return t('ai_review_popover_status_failed');
      case 'OVERRIDDEN':
        return t('ai_review_popover_status_overridden');
      case 'PENDING':
        return t('ai_review_popover_status_pending');
      default:
        return status;
    }
  }

  function failureReasonLabel(reason: FailureReason) {
    switch (reason) {
      case 'NO_PROVIDER':
        return t('ai_review_failure_no_provider');
      case 'PROVIDER_ERROR':
        return t('ai_review_failure_provider_error');
      case 'OUT_OF_CREDITS':
        return t('ai_review_failure_out_of_credits');
      case 'TEMPLATE_ERROR':
        return t('ai_review_failure_template_error');
      case 'PARSE_ERROR':
        return t('ai_review_failure_parse_error');
      default:
        return reason;
    }
  }

  return { statusLabel, failureReasonLabel };
};
