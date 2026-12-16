import { Box, Typography } from '@mui/material';
import { SleepyMouseImage } from 'tg.component/common/SleepyMouseImage';

type Props = { message: string };

export const ContributorsEmptyState = ({ message }: Props) => {
  return (
    <Box
      display="flex"
      flexDirection="column"
      alignItems="center"
      gap={3}
      py={6}
      data-cy="community-contributors-empty"
    >
      <Typography sx={{ opacity: 0.8 }}>{message}</Typography>
      <SleepyMouseImage />
    </Box>
  );
};
