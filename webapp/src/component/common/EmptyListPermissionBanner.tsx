import { Alert } from '@mui/material';
import { T } from '@tolgee/react';

import { useIsAdmin, usePreferredOrganization } from 'tg.globalContext/helpers';

type Props = {
  organizationId: number | undefined;
  managedBy: 'organization' | 'project';
};

export const EmptyListPermissionBanner = ({
  organizationId,
  managedBy,
}: Props) => {
  const isAdmin = useIsAdmin();
  const { preferredOrganization } = usePreferredOrganization();

  // The preferred organization catches up with the URL only after the page renders;
  // until then, the role and features callers derive from it are another organization's.
  const organizationReady =
    preferredOrganization && preferredOrganization.id === organizationId;

  if (isAdmin || !organizationReady || preferredOrganization.limitedView) {
    return null;
  }

  return (
    <Alert
      severity="info"
      data-cy="empty-list-permission-banner"
      sx={{ mb: 2 }}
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
