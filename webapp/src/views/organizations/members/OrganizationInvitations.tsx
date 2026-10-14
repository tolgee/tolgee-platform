import { FunctionComponent, useState } from 'react';
import { Box, Button, Typography } from '@mui/material';
import { useTranslate } from '@tolgee/react';

import { SimpleList } from 'tg.component/common/list/SimpleList';
import { useApiQuery } from 'tg.service/http/useQueryApi';

import { useOrganization } from 'tg.views/organizations/useOrganization';
import { InviteDialog } from 'tg.views/organizations/members/InviteDialog';
import { InvitationItem } from 'tg.views/organizations/members/InvitationItem';

type Props = {
  canManage: boolean;
};

export const OrganizationInvitations: FunctionComponent<Props> = ({
  canManage,
}) => {
  const organization = useOrganization();
  const { t } = useTranslate();
  const [inviteOpen, setInviteOpen] = useState(false);

  const invitationsLoadable = useApiQuery({
    url: '/v2/organizations/{organizationId}/invitations',
    method: 'get',
    path: { organizationId: organization!.id },
    options: {
      keepPreviousData: true,
    },
  });

  const invitations =
    invitationsLoadable.data?._embedded?.organizationInvitations;

  return (
    <>
      <Box
        mb={1}
        display="flex"
        justifyContent="space-between"
        alignItems="center"
      >
        <Typography variant="h6">{t('invitations_title')}</Typography>
        {canManage && (
          <>
            <Button
              color="primary"
              variant="contained"
              onClick={() => setInviteOpen(true)}
              data-cy="invite-generate-button"
            >
              {t('invitations_invite_button')}
            </Button>
            <InviteDialog
              onClose={() => setInviteOpen(false)}
              open={inviteOpen}
            />
          </>
        )}
      </Box>

      {!invitations && !invitationsLoadable.isLoading && (
        <Box m={4} display="flex" justifyContent="center">
          <Typography color="textSecondary">
            {t('invite_user_nothing_found')}
          </Typography>
        </Box>
      )}

      {!!invitations?.length && (
        <SimpleList
          data={invitations}
          renderItem={(i) => (
            <InvitationItem invitation={i} canManage={canManage} />
          )}
        />
      )}

      <Box mt={4} />
    </>
  );
};
