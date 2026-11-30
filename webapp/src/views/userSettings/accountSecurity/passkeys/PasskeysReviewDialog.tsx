import { useEffect, useState } from 'react';
import {
  Box,
  Button,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  Typography,
} from '@mui/material';
import { T } from '@tolgee/react';

import { useApiQuery } from 'tg.service/http/useQueryApi';
import { useConfig, useUser } from 'tg.globalContext/helpers';
import { BoxLoading } from 'tg.component/common/BoxLoading';
import {
  clearPasskeysReview,
  passkeysReviewAction,
  usePasskeysReviewDueFor,
} from 'tg.component/security/passkeys/passkeysReview';
import { PasskeyList } from 'tg.views/userSettings/accountSecurity/passkeys/PasskeyList';

export const PasskeysReviewDialog = () => {
  const user = useUser();
  const config = useConfig();
  const dueFor = usePasskeysReviewDueFor();
  const action = passkeysReviewAction(
    dueFor,
    user,
    Boolean(config.passkeysEnabled)
  );

  const [open, setOpen] = useState(false);

  useEffect(() => {
    if (action === 'show') {
      setOpen(true);
    } else if (action === 'clear' && !open) {
      clearPasskeysReview();
    }
  }, [action]);

  useEffect(() => {
    if (!user) setOpen(false);
  }, [user?.id]);

  if (!open || !user) return null;

  return (
    <ReviewDialog
      onClose={() => {
        clearPasskeysReview();
        setOpen(false);
      }}
    />
  );
};

const ReviewDialog = ({ onClose }: { onClose: () => void }) => {
  const passkeysLoadable = useApiQuery({
    url: '/v2/user/passkeys',
    method: 'get',
  });
  const passkeys = passkeysLoadable.data?._embedded?.passkeys ?? [];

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
        <Button
          variant="contained"
          color="primary"
          onClick={onClose}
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
        </Button>
      </DialogActions>
    </Dialog>
  );
};
