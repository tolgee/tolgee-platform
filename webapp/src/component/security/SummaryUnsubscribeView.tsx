import { useState } from 'react';
import {
  Box,
  FormControlLabel,
  Link as MuiLink,
  Radio,
  RadioGroup,
  Typography,
} from '@mui/material';
import { T, useTranslate } from '@tolgee/react';
import { Link } from 'react-router-dom';

import { LINKS } from 'tg.constants/links';
import { useConfig } from 'tg.globalContext/helpers';
import LoadingButton from 'tg.component/common/form/LoadingButton';
import { TextField } from 'tg.component/common/TextField';
import { CompactView } from 'tg.component/layout/CompactView';
import { DashboardPage } from 'tg.component/layout/DashboardPage';
import { Alert } from 'tg.component/common/Alert';
import { FieldLabel } from 'tg.component/FormField';
import { useUrlSearch } from 'tg.hooks/useUrlSearch';
import { useApiMutation } from 'tg.service/http/useQueryApi';
import { components } from 'tg.service/apiSchema.generated';
import { TranslatedError } from 'tg.translationTools/TranslatedError';

type Reason = NonNullable<
  components['schemas']['SummaryUnsubscribeRequest']['reason']
>;

const LINK_ERRORS = ['invalid_jwt_token', 'expired_jwt_token'];

const SummaryUnsubscribeView = () => {
  const { t } = useTranslate();
  const config = useConfig();
  const token = useUrlSearch().token as string | undefined;
  const [reason, setReason] = useState<Reason>();
  const [otherText, setOtherText] = useState('');

  const unsubscribe = useApiMutation({
    url: '/api/public/notifications/summary-unsubscribe',
    method: 'post',
    fetchOptions: { disableAuthRedirect: true, disableAutoErrorHandle: true },
  });

  const reasons: { value: Reason; label: string }[] = [
    {
      value: 'TOO_MANY_EMAILS',
      label: t('summary_unsubscribe_reason_too_many_emails'),
    },
    { value: 'NOT_USEFUL', label: t('summary_unsubscribe_reason_not_useful') },
    {
      value: 'NOT_USING_TOLGEE',
      label: t('summary_unsubscribe_reason_not_using_tolgee'),
    },
    {
      value: 'DID_NOT_ASK',
      label: t('summary_unsubscribe_reason_did_not_ask'),
    },
    { value: 'OTHER', label: t('summary_unsubscribe_reason_other') },
  ];

  const invalidLink =
    !token || LINK_ERRORS.includes(unsubscribe.error?.code ?? '');

  const submit = () =>
    unsubscribe.mutate({
      query: { token: token! },
      content: {
        'application/json': {
          reason,
          otherText: reason === 'OTHER' && otherText ? otherText : undefined,
        },
      },
    });

  return (
    <DashboardPage>
      <CompactView
        windowTitle={t('summary_unsubscribe_title')}
        title={t('summary_unsubscribe_title')}
        primaryContent={
          <Box display="grid" gap={2}>
            {invalidLink && (
              <Alert
                severity="error"
                data-cy="summary-unsubscribe-invalid-link"
              >
                <T keyName="summary_unsubscribe_invalid_link" />
              </Alert>
            )}
            {!invalidLink && unsubscribe.error && (
              <Alert severity="error">
                <TranslatedError
                  code={unsubscribe.error.code ?? 'unexpected_error_occurred'}
                />
              </Alert>
            )}
            {unsubscribe.isSuccess && (
              <Alert severity="success" data-cy="summary-unsubscribe-done">
                <T keyName="summary_unsubscribe_done" />
              </Alert>
            )}
            {!invalidLink && !unsubscribe.isSuccess && (
              <>
                {config.billing.enabled && (
                  <Box display="grid">
                    <FieldLabel>
                      {t('summary_unsubscribe_reason_question')}
                    </FieldLabel>
                    <RadioGroup
                      value={reason ?? ''}
                      onChange={(_, value) => setReason(value as Reason)}
                    >
                      {reasons.map((r) => (
                        <FormControlLabel
                          key={r.value}
                          value={r.value}
                          sx={{ justifySelf: 'start' }}
                          control={
                            <Radio
                              size="small"
                              sx={{ py: 0.25 }}
                              data-cy="summary-unsubscribe-reason"
                              data-cy-reason={r.value}
                            />
                          }
                          label={r.label}
                        />
                      ))}
                    </RadioGroup>
                    {reason === 'OTHER' && (
                      <TextField
                        value={otherText}
                        onChange={(e) => setOtherText(e.target.value)}
                        placeholder={t(
                          'summary_unsubscribe_reason_other_placeholder'
                        )}
                        inputProps={{ maxLength: 500 }}
                        multiline
                        minRows={2}
                        data-cy="summary-unsubscribe-other-text"
                      />
                    )}
                  </Box>
                )}
                <LoadingButton
                  color="primary"
                  variant="contained"
                  fullWidth
                  loading={unsubscribe.isLoading}
                  onClick={submit}
                  data-cy="summary-unsubscribe-button"
                >
                  <T keyName="summary_unsubscribe_button" />
                </LoadingButton>
              </>
            )}
            <Box display="flex" justifyContent="center">
              <MuiLink
                to={LINKS.USER_ACCOUNT_NOTIFICATIONS.build()}
                component={Link}
              >
                <Typography variant="body2">
                  <T keyName="summary_unsubscribe_settings_link" />
                </Typography>
              </MuiLink>
            </Box>
          </Box>
        }
      />
    </DashboardPage>
  );
};

export default SummaryUnsubscribeView;
