import { FunctionComponent, useEffect, useState } from 'react';
import { Box, Typography } from '@mui/material';
import { T, useTranslate } from '@tolgee/react';

import { PaginatedHateoasList } from 'tg.component/common/list/PaginatedHateoasList';
import { useApiQuery } from 'tg.service/http/useQueryApi';

import { BaseOrganizationSettingsView } from '../components/BaseOrganizationSettingsView';
import { useOrganization } from '../useOrganization';
import { MemberItem } from './MemberItem';
import { OrganizationInvitations } from 'tg.views/organizations/members/OrganizationInvitations';
import { LINKS, PARAMS } from 'tg.constants/links';
import { useReportEvent } from 'tg.hooks/useReportEvent';
import { useIsAdmin, useIsAdminOrSupporter } from 'tg.globalContext/helpers';

export const OrganizationMembersView: FunctionComponent<
  React.PropsWithChildren<unknown>
> = () => {
  const organization = useOrganization();
  const { t } = useTranslate();
  const isAdmin = useIsAdmin();
  const isAdminOrSupporter = useIsAdminOrSupporter();
  const isOwner = organization?.currentUserRole === 'OWNER';
  const canViewInvitations = isOwner || isAdminOrSupporter;
  const canManageMembers = isOwner || isAdmin;

  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);

  const membersLoadable = useApiQuery({
    url: '/v2/organizations/{id}/users',
    method: 'get',
    path: { id: organization!.id },
    query: {
      page,
      sort: ['name'],
      size: 10,
      search,
    },
    options: {
      keepPreviousData: true,
    },
  });

  const reportEvent = useReportEvent();

  useEffect(() => {
    reportEvent('ORGANIZATION_MEMBERS_VIEW');
  }, []);

  return (
    <BaseOrganizationSettingsView
      loading={membersLoadable.isFetching}
      windowTitle={t('organization_members_title')}
      link={LINKS.ORGANIZATION_MEMBERS}
      maxWidth="normal"
      navigation={[
        [
          t('organization_members_title'),
          LINKS.ORGANIZATION_MEMBERS.build({
            [PARAMS.ORGANIZATION_SLUG]: organization!.slug,
          }),
        ],
      ]}
    >
      {canViewInvitations && (
        <OrganizationInvitations canManage={canManageMembers} />
      )}
      <PaginatedHateoasList
        loadable={membersLoadable}
        title={<T keyName="organization_members_view_title" />}
        onSearchChange={setSearch}
        onPageChange={setPage}
        emptyPlaceholder={
          <Box m={4} display="flex" justifyContent="center">
            <Typography color="textSecondary">
              {t('global_nothing_found')}
            </Typography>
          </Box>
        }
        renderItem={(user) => (
          <MemberItem user={user} canManage={canManageMembers} />
        )}
      />
    </BaseOrganizationSettingsView>
  );
};
