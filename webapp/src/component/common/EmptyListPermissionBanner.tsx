import { Alert } from '@mui/material';
import { T } from '@tolgee/react';

import {
  useIsAdminOrSupporter,
  usePreferredOrganization,
} from 'tg.globalContext/helpers';

type Props = {
  organizationId: number | undefined;
  managedBy: 'organization' | 'project';
};

export const EmptyListPermissionBanner = ({
  organizationId,
  managedBy,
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
      {managedBy === 'organization' ? (
        <T
          keyName="empty_list_no_permission_organization"
          defaultValue="You don't have permission to add anything here. Ask an organization owner or maintainer to add it or change your role."
        />
      ) : (
        <T
          keyName="empty_list_no_permission_project"
          defaultValue="You don't have permission to add anything here. Ask someone who manages this project to add it or change your permissions."
        />
      )}
    </Alert>
  );
};
