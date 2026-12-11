import { useEffect, useRef, useState } from 'react';
import {
  Box,
  Button,
  Dialog,
  DialogContent,
  styled,
  Typography,
} from '@mui/material';
import { alpha } from '@mui/material/styles';
import { Key01 } from '@untitled-ui/icons-react';
import { T } from '@tolgee/react';
import { useQueryClient } from 'react-query';

import {
  invalidateUrlPrefix,
  useApiMutation,
} from 'tg.service/http/useQueryApi';
import { useGlobalActions } from 'tg.globalContext/GlobalContext';
import type { PasskeyPromptTrigger } from 'tg.globalContext/useAuthService';
import { AddPasskeyDialog } from 'tg.views/userSettings/accountSecurity/passkeys/AddPasskeyDialog';
import { usePasskeyRegistration } from 'tg.views/userSettings/accountSecurity/passkeys/usePasskeyRegistration';
import { usePasskeyPrompt } from 'tg.views/userSettings/accountSecurity/passkeys/usePasskeyPrompt';

const TITLE_ID = 'passkey-prompt-title';

const StyledContent = styled(DialogContent)`
  display: flex;
  flex-direction: column;
  gap: ${({ theme }) => theme.spacing(2)};
  padding: ${({ theme }) => theme.spacing(4)};
`;

const StyledIcon = styled(Box)`
  display: flex;
  align-items: center;
  justify-content: center;
  width: ${({ theme }) => theme.spacing(7)};
  height: ${({ theme }) => theme.spacing(7)};
  border-radius: 50%;
  color: ${({ theme }) => theme.palette.primary.main};
  background: ${({ theme }) => alpha(theme.palette.primary.main, 0.12)};
`;

const StyledKeyIcon = styled(Key01)`
  width: ${({ theme }) => theme.spacing(3.5)};
  height: ${({ theme }) => theme.spacing(3.5)};
`;

export const PasskeyPrompt = () => {
  const { refetchInitialData } = useGlobalActions();
  const queryClient = useQueryClient();
  const prompt = usePasskeyPrompt();
  const [addingAfter, setAddingAfter] = useState<PasskeyPromptTrigger>();
  const registeredRef = useRef(false);

  const skipLoadable = useApiMutation({
    url: '/v2/user/passkeys/prompt-skipped',
    method: 'put',
    fetchOptions: {
      disableAutoErrorHandle: true,
    },
  });

  const registration = usePasskeyRegistration({
    onRegistered: () => {
      registeredRef.current = true;
      invalidateUrlPrefix(queryClient, '/v2/user/passkeys');
      return refetchInitialData();
    },
  });

  function recordSkip(trigger: PasskeyPromptTrigger) {
    skipLoadable
      .mutateAsync({ content: { 'application/json': { trigger } } })
      .then(() => refetchInitialData())
      .catch(() => {});
  }

  function handleSkip() {
    if (!prompt.trigger) return;
    recordSkip(prompt.trigger);
    prompt.close();
  }

  function handleAdd() {
    registeredRef.current = false;
    setAddingAfter(prompt.trigger);
    prompt.close();
    registration.open();
  }

  const addDialogOpen = Boolean(registration.step);

  useEffect(() => {
    if (!addingAfter || addDialogOpen) return;
    if (!registeredRef.current) recordSkip(addingAfter);
    setAddingAfter(undefined);
  }, [addingAfter, addDialogOpen]);

  return (
    <>
      <Dialog
        open={Boolean(prompt.trigger)}
        onClose={(_, reason) => {
          if (reason === 'backdropClick') return;
          handleSkip();
        }}
        fullWidth
        maxWidth="xs"
        aria-labelledby={TITLE_ID}
        data-cy="passkey-prompt-dialog"
        data-cy-trigger={prompt.trigger}
      >
        <StyledContent>
          <StyledIcon>
            <StyledKeyIcon aria-hidden />
          </StyledIcon>
          <Typography variant="h4" component="h2" id={TITLE_ID}>
            <T
              keyName="passkey-prompt-title"
              defaultValue="Sign in faster next time"
            />
          </Typography>
          <Typography color="text.secondary">
            <T
              keyName="passkey-prompt-message"
              defaultValue="Add a passkey to sign in faster next time. You won't need to enter your password or 2FA code every time."
            />
          </Typography>
          <Box display="flex" flexDirection="column" gap={1} mt={1}>
            <Button
              variant="contained"
              color="primary"
              size="large"
              fullWidth
              onClick={handleAdd}
              data-cy="passkey-prompt-add"
            >
              <T keyName="passkey-add-button" defaultValue="Add passkey" />
            </Button>
            <Button
              size="large"
              fullWidth
              onClick={handleSkip}
              data-cy="passkey-prompt-not-now"
            >
              <T keyName="passkey-prompt-not-now" defaultValue="Not now" />
            </Button>
          </Box>
        </StyledContent>
      </Dialog>
      <AddPasskeyDialog registration={registration} />
    </>
  );
};
