import { Box } from '@mui/material';

export const UserMessage = ({ text }: { text: string }) => (
  <Box display="flex" justifyContent="flex-end" mb={3}>
    <Box
      data-cy="assistant-message-user"
      sx={{
        maxWidth: '80%',
        px: 2,
        py: 1.25,
        borderRadius: '16px 16px 4px 16px',
        bgcolor: 'emphasis.100',
        fontSize: 16,
        whiteSpace: 'pre-wrap',
        overflowWrap: 'anywhere',
      }}
    >
      {text}
    </Box>
  </Box>
);
