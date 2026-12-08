import { useEffect, useState } from 'react';
import {
  Alert,
  Box,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  Typography,
} from '@mui/material';
import { T } from '@tolgee/react';

import { useApiMutation, useApiQuery } from 'tg.service/http/useQueryApi';
import { useUser } from 'tg.globalContext/helpers';
import { useGlobalActions } from 'tg.globalContext/GlobalContext';
import { BoxLoading } from 'tg.component/common/BoxLoading';
import LoadingButton from 'tg.component/common/form/LoadingButton';
import { TranslatedError } from 'tg.translationTools/TranslatedError';
import { PasskeyList } from 'tg.views/userSettings/accountSecurity/passkeys/PasskeyList';
import { usePasskeysAvailableForUser } from 'tg.views/userSettings/accountSecurity/passkeys/usePasskeysAvailableForUser';

export const PasskeysReviewDialog = () => {
  const user = useUser();
  const canReview = usePasskeysAvailableForUser();
  const reviewRequired = Boolean(canReview && user?.passkeysReviewRequired);
  const [openForUserId, setOpenForUserId] = useState<number>();

  useEffect(() => {
    if (reviewRequired) setOpenForUserId(user?.id);
  }, [reviewRequired, user?.id]);

  if (!user || !canReview || openForUserId !== user.id) return null;

  return <ReviewDialog onConfirmed={() => setOpenForUserId(undefined)} />;
};

const ReviewDialog = ({ onConfirmed }: { onConfirmed: () => void }) => {
  const { refetchInitialData } = useGlobalActions();
  const [confirming, setConfirming] = useState(false);

  const passkeysLoadable = useApiQuery({
    url: '/v2/user/passkeys',
    method: 'get',
  });
  const passkeys = passkeysLoadable.data?._embedded?.passkeys ?? [];

  const confirmLoadable = useApiMutation({
    url: '/v2/user/passkeys/review-confirmed',
    method: 'put',
  });

  async function confirm() {
    setConfirming(true);
    try {
      await confirmLoadable.mutateAsync({});
      await refetchInitialData();
    } catch (e) {
      setConfirming(false);
      return;
    }
    onConfirmed();
  }

  return (
    <Dialog open fullWidth maxWidth="sm" data-cy="passkeys-review-dialog">
      <DialogTitle>
        <T
          keyName="passkeys-review-title"
          defaultValue="Review your passkeys"
        />
      </DialogTitle>
      <DialogContent>
        <Typography variant="body2">
          <T
            keyName="passkeys-review-message"
            defaultValue="Your password was changed. These passkeys can still sign in to your account. Remove any you don't recognize."
          />
        </Typography>
        {passkeysLoadable.isLoading ? (
          <BoxLoading />
        ) : passkeysLoadable.isError ? (
          <Alert
            severity="error"
            sx={{ mt: 2 }}
            data-cy="passkeys-review-error"
          >
            <TranslatedError
              code={passkeysLoadable.error?.code || 'unexpected_error_occurred'}
            />
          </Alert>
        ) : passkeys.length > 0 ? (
          <PasskeyList passkeys={passkeys} />
        ) : (
          <Box mt={2} data-cy="passkeys-review-empty">
            <Typography variant="body2" fontWeight={500}>
              <T
                keyName="passkeys-review-empty"
                defaultValue="You have no passkeys left."
              />
            </Typography>
          </Box>
        )}
      </DialogContent>
      <DialogActions>
        {passkeysLoadable.isError ? (
          <LoadingButton
            variant="contained"
            color="primary"
            loading={passkeysLoadable.isFetching}
            onClick={() => passkeysLoadable.refetch()}
            data-cy="passkeys-review-retry"
          >
            <T keyName="global_retry_button" defaultValue="Retry" />
          </LoadingButton>
        ) : (
          <LoadingButton
            variant="contained"
            color="primary"
            loading={confirming}
            disabled={!passkeysLoadable.isSuccess}
            onClick={confirm}
            data-cy="passkeys-review-confirm"
          >
            {passkeys.length > 0 || passkeysLoadable.isLoading ? (
              <T
                keyName="passkeys-review-confirm"
                defaultValue="These are mine"
              />
            ) : (
              <T keyName="global_close_button" />
            )}
          </LoadingButton>
        )}
      </DialogActions>
    </Dialog>
  );
};
