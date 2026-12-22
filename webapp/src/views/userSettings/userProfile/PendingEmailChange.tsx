import { FunctionComponent } from 'react';
import { Box, Typography } from '@mui/material';
import { T } from '@tolgee/react';

import LoadingButton from 'tg.component/common/form/LoadingButton';
import { useGlobalActions } from 'tg.globalContext/GlobalContext';
import { useApiMutation } from 'tg.service/http/useQueryApi';
import { messageService } from 'tg.service/MessageService';

type Props = {
  email: string;
  cancellable: boolean;
};

export const PendingEmailChange: FunctionComponent<Props> = ({
  email,
  cancellable,
}) => {
  const { refetchInitialData } = useGlobalActions();

  const cancelEmailChange = useApiMutation({
    url: '/v2/user/email-change',
    method: 'delete',
    options: {
      onSuccess() {
        messageService.success(<T keyName="email_change_cancelled_message" />);
        refetchInitialData();
      },
    },
  });

  return (
    <Box
      display="flex"
      alignItems="center"
      gap={2}
      flexWrap="wrap"
      data-cy="pending-email-change"
    >
      <Typography variant="body1">
        <T keyName="email_waiting_for_verification" params={{ email }} />
      </Typography>
      {cancellable && (
        <LoadingButton
          size="small"
          variant="outlined"
          loading={cancelEmailChange.isLoading}
          onClick={() =>
            cancelEmailChange.mutate({
              query: { callbackUrl: window.location.origin },
            })
          }
          data-cy="cancel-email-change-button"
        >
          <T keyName="email_change_cancel_button" />
        </LoadingButton>
      )}
    </Box>
  );
};
