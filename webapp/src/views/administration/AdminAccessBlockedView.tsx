import { Box, Button, Typography } from '@mui/material';
import { useTranslate } from '@tolgee/react';

import { EmptyState } from 'tg.component/common/EmptyState';
import { DashboardPage } from 'tg.component/layout/DashboardPage';
import {
  useGlobalActions,
  useGlobalContext,
} from 'tg.globalContext/GlobalContext';
import { useWindowTitle } from 'tg.hooks/useWindowTitle';

export const AdminAccessBlockedView = () => {
  const { t } = useTranslate();
  const { refetchInitialData } = useGlobalActions();
  const customMessage = useGlobalContext(
    (c) => c.initialData.authInfo?.adminAccessBlockedMessage
  );
  const isFetching = useGlobalContext((c) => c.initialData.isFetching);

  useWindowTitle(t('administration_title'));

  return (
    <DashboardPage>
      <EmptyState>
        <Box
          display="grid"
          justifyItems="center"
          gap={2}
          textAlign="center"
          data-cy="admin-access-blocked"
        >
          <Typography variant="h4">
            {t('admin_access_blocked_title')}
          </Typography>
          <Typography color="text.secondary" whiteSpace="pre-line">
            {customMessage || t('admin_access_blocked_message')}
          </Typography>
          <Button
            color="primary"
            variant="contained"
            disabled={isFetching}
            onClick={() => refetchInitialData()}
            data-cy="admin-access-blocked-retry"
          >
            {t('admin_access_blocked_retry')}
          </Button>
        </Box>
      </EmptyState>
    </DashboardPage>
  );
};
