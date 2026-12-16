import { Alert } from '@mui/material';
import { useTranslate } from '@tolgee/react';
import { useFormikContext } from 'formik';

import { RuleFormValues } from 'tg.ee.module/aiReview/rules/dialog/useRuleFormValues';

export const RuleExistingResultsInfo = () => {
  const { t } = useTranslate();
  const { values } = useFormikContext<RuleFormValues>();

  return (
    <Alert severity="info" data-cy="ai-review-rule-form-existing-info">
      <div>{t('ai_review_rule_form_existing_results_info')}</div>
      {!values.never && (
        <div>{t('ai_review_rule_form_batch_operation_hint')}</div>
      )}
    </Alert>
  );
};
