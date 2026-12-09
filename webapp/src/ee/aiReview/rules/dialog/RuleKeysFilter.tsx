import { useTranslate } from '@tolgee/react';
import { useFormikContext } from 'formik';

import { KeysFilterField } from 'tg.component/KeysFilterField';
import { RuleFormValues } from 'tg.ee.module/aiReview/rules/dialog/useRuleFormValues';

export const RuleKeysFilter = () => {
  const { t } = useTranslate();
  const { values, setFieldValue } = useFormikContext<RuleFormValues>();

  return (
    <KeysFilterField
      label={t('ai_review_rule_form_filter_keys_label', 'Filter keys')}
      value={values}
      onChange={(changed) =>
        Object.entries(changed).forEach(([field, value]) =>
          setFieldValue(field, value)
        )
      }
      dataCy="ai-review-rule-form-keys-filter"
    />
  );
};
