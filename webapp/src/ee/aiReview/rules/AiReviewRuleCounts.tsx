import React from 'react';
import { Box, Link, Tooltip, styled } from '@mui/material';
import { useTranslate } from '@tolgee/react';
import {
  AlertTriangle,
  CheckCircleBroken,
  Circle,
} from '@untitled-ui/icons-react';

import { components } from 'tg.service/apiSchema.generated';

type AiReviewRuleModel = components['schemas']['AiReviewRuleModel'];

// Stats as icon + number (details in the tooltip), then "Retry failed" a bit apart.
const StyledCounts = styled(Box)`
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: flex-end;
  column-gap: ${({ theme }) => theme.spacing(3)};
  row-gap: ${({ theme }) => theme.spacing(0.5)};
  flex-shrink: 0;
  white-space: nowrap;
  color: ${({ theme }) => theme.palette.text.secondary};
  font-size: ${({ theme }) => theme.typography.body2.fontSize}px;

  & svg {
    width: 16px;
    height: 16px;
    flex-shrink: 0;
  }
`;

const StyledStats = styled(Box)`
  display: flex;
  align-items: center;
  gap: ${({ theme }) => theme.spacing(1.5)};
`;

const StyledStat = styled('span')`
  display: inline-flex;
  align-items: center;
  gap: ${({ theme }) => theme.spacing(0.5)};
  cursor: default;
  font-variant-numeric: tabular-nums;

  &.error {
    color: ${({ theme }) => theme.palette.error.main};
  }
`;

type Props = {
  rule: AiReviewRuleModel;
  canRetry: boolean;
  onRetry: () => void;
};

export const AiReviewRuleCounts = ({ rule, canRetry, onRetry }: Props) => {
  const { t } = useTranslate();
  const isScoreOnly = rule.mode === 'SCORE_ONLY';
  const counts = rule.counts;

  if (!counts) {
    return null;
  }

  const notReviewedText = isScoreOnly
    ? t('ai_review_rule_not_scored_tooltip', { count: counts.backlog })
    : t('ai_review_rule_not_reviewed_tooltip', { count: counts.backlog });
  const markedText = t('ai_review_rule_counts_marked', {
    count: counts.autoReviewed,
  });
  const failedText = t('ai_review_rule_counts_failed_tooltip', {
    count: counts.failed,
  });

  return (
    <StyledCounts
      data-cy="ai-review-rule-counts"
      data-cy-mode={isScoreOnly ? 'SCORE_ONLY' : 'ACTIVE'}
      data-cy-failed={String(counts.failed)}
      onClick={(e: React.MouseEvent) => e.stopPropagation()}
    >
      <StyledStats>
        {isScoreOnly ? (
          // No icon reads as "scored" well, so it stays a short text.
          <StyledStat data-cy="ai-review-rule-scored">
            {t('ai_review_rule_counts_scored', { count: counts.scored })}
          </StyledStat>
        ) : (
          <Tooltip title={markedText} disableInteractive>
            {/* Icon + number on screen; screen readers read the whole sentence. */}
            <StyledStat
              role="img"
              aria-label={markedText}
              data-cy="ai-review-rule-marked"
            >
              <CheckCircleBroken />
              {counts.autoReviewed}
            </StyledStat>
          </Tooltip>
        )}
        {counts.backlog > 0 && (
          <Tooltip
            title={
              <>
                <div data-cy="ai-review-rule-not-reviewed-tooltip">
                  {notReviewedText}
                </div>
                <div>{t('ai_review_rule_form_batch_operation_hint')}</div>
              </>
            }
            disableInteractive
          >
            <StyledStat
              role="img"
              aria-label={notReviewedText}
              data-cy="ai-review-rule-not-reviewed"
            >
              <Circle />
              {counts.backlog}
            </StyledStat>
          </Tooltip>
        )}
        {!isScoreOnly && counts.failed > 0 && (
          <Tooltip title={failedText} disableInteractive>
            <StyledStat
              className="error"
              role="img"
              aria-label={failedText}
              data-cy="ai-review-rule-failed"
            >
              <AlertTriangle />
              {counts.failed}
            </StyledStat>
          </Tooltip>
        )}
      </StyledStats>
      {canRetry && !isScoreOnly && counts.failed > 0 && (
        <Link
          component="button"
          color="inherit"
          underline="hover"
          onClick={onRetry}
          sx={(theme) => ({
            '&:hover': { color: theme.palette.primary.main },
          })}
          data-cy="ai-review-rule-retry-failed"
        >
          {t('ai_review_rule_retry_failed_short')}
        </Link>
      )}
    </StyledCounts>
  );
};
