import { ReactNode } from 'react';
import { Alert } from '@mui/material';

import {
  useIsAdminOrSupporter,
  usePreferredOrganization,
} from 'tg.globalContext/helpers';

type Props = {
  organizationId: number | undefined;
  children: ReactNode;
};

export const EmptyListPermissionBanner = ({
  organizationId,
  children,
}: Props) => {
  const isAdminOrSupporter = useIsAdminOrSupporter();
  const { preferredOrganization } = usePreferredOrganization();

  // Right after navigation, callers' role and features still come from the previous organization.
  const isPreferredOrganization = preferredOrganization?.id === organizationId;

  if (
    isAdminOrSupporter ||
    !preferredOrganization ||
    !isPreferredOrganization ||
    preferredOrganization.limitedView
  ) {
    return null;
  }

  return (
    <Alert
      severity="info"
      data-cy="empty-list-permission-banner"
      sx={{ mt: 1, mb: 2 }}
    >
      {children}
    </Alert>
  );
};
