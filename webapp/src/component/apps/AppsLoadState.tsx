import React from 'react';
import { Box, Button, Typography } from '@mui/material';

import { BoxLoading } from 'tg.component/common/BoxLoading';

type Props = {
  loading: boolean;
  error: boolean;
  onRetry: () => void;
  errorMessage: React.ReactNode;
  retryLabel: React.ReactNode;
  loadingDataCy: string;
  errorDataCy: string;
  retryDataCy: string;
};

export const AppsLoadState = ({
  loading,
  error,
  onRetry,
  errorMessage,
  retryLabel,
  loadingDataCy,
  errorDataCy,
  retryDataCy,
}: Props) => {
  if (loading) {
    return <BoxLoading p={2} data-cy={loadingDataCy} />;
  }
  if (error) {
    return (
      <Box display="flex" alignItems="center" gap={2} data-cy={errorDataCy}>
        <Typography variant="body2" color="text.secondary">
          {errorMessage}
        </Typography>
        <Button
          size="small"
          variant="outlined"
          data-cy={retryDataCy}
          onClick={onRetry}
        >
          {retryLabel}
        </Button>
      </Box>
    );
  }
  return null;
};
