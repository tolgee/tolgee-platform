import { ReactNode } from 'react';
import { Box } from '@mui/material';
import { Clock } from '@untitled-ui/icons-react';

export const EmailSentLabel = ({ children }: { children: ReactNode }) => (
  <Box
    display="flex"
    alignItems="center"
    gap={0.75}
    alignSelf="center"
    color="text.secondary"
    fontSize={(theme) => theme.typography.body2.fontSize}
  >
    <Clock width={16} height={16} />
    {children}
  </Box>
);
