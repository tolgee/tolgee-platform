import { Chip, Tooltip } from '@mui/material';
import { useTranslate } from '@tolgee/react';
import { CheckCircleBroken } from '@untitled-ui/icons-react';

import { components } from 'tg.service/apiSchema.generated';
import { ruleKind } from 'tg.ee.module/aiReview/rules/ruleKind';

type AiReviewRuleModel = components['schemas']['AiReviewRuleModel'];

type Props = {
  rule: AiReviewRuleModel;
};

export const AiReviewRuleModeChip = ({ rule }: Props) => {
  const { t } = useTranslate();
  const kind = ruleKind(rule);

  function modeLabel() {
    if (kind === 'NEVER') {
      return t('ai_review_rule_mode_no_review');
    }
    return kind === 'SCORE_ONLY'
      ? t('ai_review_rule_mode_score_only')
      : t('ai_review_rule_mode_auto_mark_threshold', {
          threshold: rule.threshold,
        });
  }

  function modeHint() {
    if (kind === 'NEVER') {
      return t('ai_review_rule_mode_no_review_hint');
    }
    return kind === 'SCORE_ONLY'
      ? t('ai_review_rule_mode_score_only_hint')
      : t('ai_review_rule_mode_auto_mark_hint', { threshold: rule.threshold });
  }

  return (
    <Tooltip title={modeHint()} disableInteractive>
      <Chip
        size="small"
        data-cy="ai-review-rule-mode"
        data-cy-mode={rule.mode}
        label={modeLabel()}
        icon={
          kind === 'LIVE' ? (
            <CheckCircleBroken width={16} height={16} />
          ) : undefined
        }
        sx={
          kind === 'NEVER'
            ? undefined
            : (theme) => ({
                '& .MuiChip-icon': { color: 'inherit' },
                color:
                  kind === 'SCORE_ONLY'
                    ? theme.palette.tokens.secondary.contrast
                    : theme.palette.tokens.success.contrast,
                backgroundColor:
                  kind === 'SCORE_ONLY'
                    ? theme.palette.tokens.secondary.main
                    : theme.palette.tokens.success.main,
              })
        }
      />
    </Tooltip>
  );
};
