import {
  Box,
  FormControlLabel,
  Radio,
  RadioGroup,
  Tooltip,
} from '@mui/material';
import { useTranslate } from '@tolgee/react';
import { useFormikContext } from 'formik';

import { FieldLabel } from 'tg.component/FormField';
import { RuleFormValues } from 'tg.ee.module/aiReview/rules/dialog/useRuleFormValues';

type Props = {
  takenBy?: string;
};

export const RuleModeSelect = ({ takenBy }: Props) => {
  const { t } = useTranslate();
  const { values, setFieldValue } = useFormikContext<RuleFormValues>();

  return (
    <Box display="grid">
      <FieldLabel>{t('ai_review_rule_form_review_mode_label')}</FieldLabel>
      <RadioGroup
        value={values.mode}
        onChange={(_, mode) => setFieldValue('mode', mode)}
        data-cy="ai-review-rule-form-mode"
      >
        <Tooltip
          title={
            takenBy ? (
              <span data-cy="ai-review-rule-form-score-only-taken-hint">
                {t('ai_review_rule_form_score_only_taken_hint', {
                  name: takenBy,
                })}
              </span>
            ) : (
              ''
            )
          }
        >
          <span
            style={{ alignSelf: 'flex-start' }}
            data-cy="ai-review-rule-form-mode-score-only-wrapper"
          >
            <FormControlLabel
              value="SCORE_ONLY"
              disabled={Boolean(takenBy)}
              control={
                <Radio
                  size="small"
                  sx={{ py: 0.25 }}
                  data-cy="ai-review-rule-form-mode-score-only"
                />
              }
              label={t('ai_review_rule_mode_score_only')}
            />
          </span>
        </Tooltip>
        <FormControlLabel
          value="ACTIVE"
          sx={{ justifySelf: 'start' }}
          control={
            <Radio
              size="small"
              sx={{ py: 0.25 }}
              data-cy="ai-review-rule-form-mode-active"
            />
          }
          label={t('ai_review_rule_form_score_and_mark_label')}
        />
      </RadioGroup>
    </Box>
  );
};
