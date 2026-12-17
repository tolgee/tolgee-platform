import React, { useState } from 'react';
import { Box, IconButton, InputBase } from '@mui/material';
import { ArrowUp } from '@untitled-ui/icons-react';
import { useTranslate } from '@tolgee/react';

import { AssistantCard } from 'tg.ee.module/assistant/components/AssistantCard';

type Props = {
  placeholder: string;
  disabled?: boolean;
  onSend: (message: string) => void;
};

export const ChatInput: React.FC<React.PropsWithChildren<Props>> = ({
  placeholder,
  disabled,
  onSend,
  children,
}) => {
  const { t } = useTranslate();
  const [text, setText] = useState('');
  const canSend = !disabled && Boolean(text.trim());

  const send = () => {
    if (!canSend) {
      return;
    }
    onSend(text.trim());
    setText('');
  };

  return (
    <AssistantCard
      sx={{ p: 1.5, pb: 1, borderRadius: '16px', opacity: disabled ? 0.6 : 1 }}
    >
      <InputBase
        fullWidth
        multiline
        minRows={2}
        maxRows={8}
        disabled={disabled}
        placeholder={placeholder}
        value={text}
        onChange={(e) => setText(e.target.value)}
        onKeyDown={(e) => {
          if (e.key === 'Enter' && !e.shiftKey && !e.nativeEvent.isComposing) {
            e.preventDefault();
            send();
          }
        }}
        inputProps={{
          'aria-label': t('assistant_input_label', 'Message'),
          'data-cy': 'assistant-input',
        }}
        sx={{ fontSize: 16, px: 0.5 }}
      />
      <Box display="flex" alignItems="center" gap={2} mt={0.5} flexWrap="wrap">
        {children}
        <Box flexGrow={1} />
        <IconButton
          aria-label={t('assistant_send', 'Send')}
          disabled={!canSend}
          onClick={send}
          data-cy="assistant-send"
          sx={{
            width: 36,
            height: 36,
            bgcolor: 'primary.main',
            color: 'primary.contrastText',
            '&:hover': { bgcolor: 'primary.dark' },
            '&.Mui-disabled': { bgcolor: 'action.disabledBackground' },
          }}
        >
          <ArrowUp width={20} height={20} />
        </IconButton>
      </Box>
    </AssistantCard>
  );
};
