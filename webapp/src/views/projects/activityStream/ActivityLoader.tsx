import { Box, Button } from '@mui/material';
import { T } from '@tolgee/react';
import { BoxLoading } from 'tg.component/common/BoxLoading';

type Props = {
  isError: boolean;
  onRetry: () => void;
};

export const ActivityLoader = ({ isError, onRetry }: Props) => {
  if (!isError) return <BoxLoading />;
  return (
    <Box display="flex" justifyContent="center" p={2}>
      <Button onClick={onRetry} data-cy="activity-load-more">
        <T keyName="global_load_more" />
      </Button>
    </Box>
  );
};
