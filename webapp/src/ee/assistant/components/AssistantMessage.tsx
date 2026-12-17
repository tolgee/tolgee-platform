import React from 'react';
import { Box } from '@mui/material';

import { AssistantMark } from 'tg.ee.module/assistant/components/AssistantMark';

export const AssistantMessage: React.FC<
  React.PropsWithChildren<{ mark: boolean }>
> = ({ children, mark }) => (
  <Box
    display="flex"
    gap={1.5}
    mb={3}
    alignItems="flex-start"
    data-cy="assistant-message-assistant"
  >
    <Box pt={0.25} width={28} flexShrink={0}>
      {mark && <AssistantMark />}
    </Box>
    <Box
      minWidth={0}
      flexGrow={1}
      display="flex"
      flexDirection="column"
      gap={1.25}
      fontSize={16}
      lineHeight={1.55}
    >
      {children}
    </Box>
  </Box>
);
