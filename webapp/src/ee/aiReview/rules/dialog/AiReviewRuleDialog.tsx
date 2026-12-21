import {
  Alert,
  Box,
  Button,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  styled,
} from '@mui/material';
import { T, useTranslate } from '@tolgee/react';
import { Formik } from 'formik';
import { useQueryClient } from 'react-query';

import { components } from 'tg.service/apiSchema.generated';
import {
  matchUrlPrefix,
  useApiMutation,
  useApiQuery,
} from 'tg.service/http/useQueryApi';
import { useProject } from 'tg.hooks/useProject';
import { useMessage } from 'tg.hooks/useSuccessMessage';
import LoadingButton from 'tg.component/common/form/LoadingButton';
import { TextField } from 'tg.component/common/form/fields/TextField';

import { RuleAppliesTo } from 'tg.ee.module/aiReview/rules/dialog/RuleAppliesTo';
import { RuleThresholdField } from 'tg.ee.module/aiReview/rules/dialog/RuleThresholdField';
import { RulePromptSelect } from 'tg.ee.module/aiReview/rules/dialog/RulePromptSelect';
import { RuleQaCheckbox } from 'tg.ee.module/aiReview/rules/dialog/RuleQaCheckbox';
import { RuleModeSelect } from 'tg.ee.module/aiReview/rules/dialog/RuleModeSelect';
import {
  RuleNeverCheckbox,
  RuleNeverInfo,
} from 'tg.ee.module/aiReview/rules/dialog/RuleNeverCheckbox';
import { RuleExistingResultsInfo } from 'tg.ee.module/aiReview/rules/dialog/RuleExistingResultsInfo';
import {
  getRuleInitialValues,
  RuleFormValues,
  ruleValuesToRequest,
} from 'tg.ee.module/aiReview/rules/dialog/useRuleFormValues';
import { ruleKind } from 'tg.ee.module/aiReview/rules/ruleKind';

type AiReviewRuleModel = components['schemas']['AiReviewRuleModel'];
const RULES_URL = '/v2/projects/{projectId}/ai-review-rules';

const StyledDialogContent = styled(DialogContent)`
  display: grid;
  gap: ${({ theme }) => theme.spacing(2)};
  margin-top: ${({ theme }) => theme.spacing(1)};
  width: 85vw;
  max-width: 600px;
`;

type Props = {
  onClose: () => void;
  rule?: AiReviewRuleModel;
};

export const AiReviewRuleDialog = ({ onClose, rule }: Props) => {
  const { t } = useTranslate();
  const project = useProject();
  const messaging = useMessage();

  const queryClient = useQueryClient();

  const rulesLoadable = useApiQuery({
    url: RULES_URL,
    method: 'get',
    path: { projectId: project.id },
  });
  const otherScoreOnlyRule = rulesLoadable.data?._embedded?.aiReviewRules?.find(
    (other) => ruleKind(other) === 'SCORE_ONLY' && other.id !== rule?.id
  );
  const scoreOnlyTaken =
    !!otherScoreOnlyRule && !(rule && ruleKind(rule) === 'SCORE_ONLY');

  async function refreshRules() {
    await queryClient.invalidateQueries(matchUrlPrefix(RULES_URL));
  }

  const createMutation = useApiMutation({
    url: '/v2/projects/{projectId}/ai-review-rules',
    method: 'post',
  });

  const updateMutation = useApiMutation({
    url: '/v2/projects/{projectId}/ai-review-rules/{ruleId}',
    method: 'put',
  });

  function handleSaved(data: AiReviewRuleModel) {
    messaging.success(
      data.never ? (
        <T keyName="ai_review_rule_never_saved" />
      ) : rule ? (
        <T keyName="ai_review_rule_update_success" />
      ) : (
        <T keyName="ai_review_rule_create_success" />
      )
    );
    onClose();
    refreshRules();
  }

  function handleSubmit(values: RuleFormValues) {
    const request = ruleValuesToRequest(values, rule?.enabled ?? true);
    if (rule) {
      return updateMutation.mutateAsync(
        {
          path: { projectId: project.id, ruleId: rule.id },
          content: { 'application/json': request },
        },
        { onSuccess: handleSaved }
      );
    }
    return createMutation.mutateAsync(
      {
        path: { projectId: project.id },
        content: { 'application/json': request },
      },
      { onSuccess: handleSaved }
    );
  }

  if (!rulesLoadable.data) {
    return null;
  }

  return (
    <Dialog
      open={true}
      onClose={onClose}
      maxWidth="md"
      data-cy="ai-review-rule-dialog"
    >
      <Formik
        initialValues={getRuleInitialValues(rule, scoreOnlyTaken)}
        onSubmit={handleSubmit}
      >
        {({ isSubmitting, handleSubmit, values }) => {
          return (
            <>
              <DialogTitle
                sx={{
                  display: 'flex',
                  flexWrap: 'wrap',
                  justifyContent: 'space-between',
                  alignItems: 'center',
                  columnGap: 2,
                }}
              >
                <span>
                  {rule
                    ? t('ai_review_rule_dialog_edit_title')
                    : t('ai_review_rule_dialog_create_title')}
                </span>
                <RuleNeverCheckbox />
              </DialogTitle>
              <StyledDialogContent data-cy="ai-review-rule-dialog-content">
                <TextField
                  name="name"
                  size="small"
                  minHeight={false}
                  label={t('ai_review_rule_form_rule_name_label')}
                  data-cy="ai-review-rule-form-name"
                />
                <RuleAppliesTo />
                <RuleNeverInfo />
                {!values.never && (
                  <>
                    <RulePromptSelect />
                    <Box display="grid" gap={0.5}>
                      <RuleModeSelect
                        takenBy={
                          scoreOnlyTaken ? otherScoreOnlyRule?.name : undefined
                        }
                      />
                      {values.mode === 'ACTIVE' &&
                        otherScoreOnlyRule?.enabled && (
                          <Alert
                            severity="warning"
                            data-cy="ai-review-rule-form-score-only-priority-warning"
                          >
                            {t(
                              'ai_review_rule_form_score_only_priority_warning',
                              { name: otherScoreOnlyRule.name }
                            )}
                          </Alert>
                        )}
                      {values.mode === 'ACTIVE' && (
                        <Box
                          display="grid"
                          gap={1}
                          mt={0.5}
                          px={2}
                          py={1.5}
                          sx={(theme) => ({
                            borderRadius: `${theme.shape.borderRadius * 2}px`,
                            background: theme.palette.tokens.text._states.hover,
                          })}
                        >
                          <RuleThresholdField />
                        </Box>
                      )}
                      <RuleQaCheckbox />
                    </Box>
                  </>
                )}
                <RuleExistingResultsInfo />
              </StyledDialogContent>
              <DialogActions>
                <Button onClick={onClose} data-cy="ai-review-rule-form-cancel">
                  {t('ai_review_rule_form_cancel')}
                </Button>
                <LoadingButton
                  loading={isSubmitting}
                  disabled={!values.name.trim() || values.noLanguages}
                  variant="contained"
                  color="primary"
                  onClick={() => handleSubmit()}
                  data-cy="ai-review-rule-form-save"
                >
                  {t('ai_review_rule_form_save')}
                </LoadingButton>
              </DialogActions>
            </>
          );
        }}
      </Formik>
    </Dialog>
  );
};
