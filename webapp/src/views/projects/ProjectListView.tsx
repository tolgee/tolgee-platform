import { useState } from 'react';
import { T, useTranslate } from '@tolgee/react';

import { EmptyListPermissionBanner } from 'tg.component/common/EmptyListPermissionBanner';
import { EmptyListMessage } from 'tg.component/common/EmptyListMessage';
import { BaseView } from 'tg.component/layout/BaseView';
import { BaseViewAddButton } from 'tg.component/layout/BaseViewAddButton';
import { DashboardPage } from 'tg.component/layout/DashboardPage';
import { LINKS } from 'tg.constants/links';
import { useApiQuery } from 'tg.service/http/useQueryApi';
import { ProjectsList } from 'tg.views/projects/ProjectsList';
import { Button } from '@mui/material';
import { Link } from 'react-router-dom';
import {
  useCanCreateProject,
  useIsAdminOrSupporter,
  usePreferredOrganization,
} from 'tg.globalContext/helpers';
import { OrganizationSwitch } from 'tg.component/organizationSwitch/OrganizationSwitch';
import { useLatchedSearchVisibility } from 'tg.views/projects/useLatchedSearchVisibility';
import { QuickStartHighlight } from 'tg.component/layout/QuickStartGuide/QuickStartHighlight';
import { CriticalUsageCircle } from 'tg.ee';
import { isAtLeastMemberOrgRole } from 'tg.fixtures/organizationRole';

export const ProjectListView = () => {
  const [page, setPage] = useState(0);
  const [search, setSearch] = useState('');
  const { preferredOrganization } = usePreferredOrganization();

  const limitedView = Boolean(preferredOrganization?.limitedView);

  const listPermitted = useApiQuery({
    url: '/v2/organizations/{slug}/projects-with-stats',
    method: 'get',
    path: { slug: preferredOrganization?.slug || '' },
    query: {
      page,
      size: 20,
      search,
      sort: ['id,desc'],
    },
    options: {
      keepPreviousData: true,
      enabled: Boolean(preferredOrganization?.slug),
    },
  });

  const { t } = useTranslate();

  const isAdminOrSupporter = useIsAdminOrSupporter();

  const isAdminAccess =
    !isAtLeastMemberOrgRole(preferredOrganization?.currentUserRole) &&
    isAdminOrSupporter;

  const addAllowed = useCanCreateProject();

  const showSearch = useLatchedSearchVisibility(
    listPermitted.data?.page?.totalElements,
    search
  );

  return (
    <DashboardPage isAdminAccess={isAdminAccess}>
      <BaseView
        windowTitle={t('projects_title')}
        title={t('projects_title')}
        titleAdornment={<OrganizationSwitch plain />}
        standaloneTitle
        onSearch={
          showSearch
            ? (value) => {
                setSearch(value);
                setPage(0);
              }
            : undefined
        }
        searchPlaceholder={t('projects_search_placeholder')}
        maxWidth={1000}
        allCentered
        addComponent={
          addAllowed && (
            <QuickStartHighlight itemKey="add_project">
              <BaseViewAddButton
                addLinkTo={LINKS.PROJECT_ADD.build()}
                label={t('projects_add_button')}
              />
            </QuickStartHighlight>
          )
        }
        addLabel={t('projects_add_button')}
        hideChildrenOnLoading={false}
        customButtons={[<CriticalUsageCircle key="usage" />]}
        loading={listPermitted.isFetching}
      >
        <ProjectsList
          loadable={listPermitted}
          variant={limitedView ? 'public' : 'default'}
          onPageChange={setPage}
          emptyPlaceholder={
            <>
              {!addAllowed && !search && !listPermitted.isFetching && (
                <EmptyListPermissionBanner
                  organizationId={preferredOrganization?.id}
                >
                  <T keyName="empty_list_no_permission_projects" />
                </EmptyListPermissionBanner>
              )}
              <EmptyListMessage
                loading={listPermitted.isFetching}
                hint={
                  addAllowed ? (
                    <Button
                      component={Link}
                      to={LINKS.PROJECT_ADD.build()}
                      color="primary"
                    >
                      <T keyName="projects_empty_action" />
                    </Button>
                  ) : undefined
                }
              >
                <T keyName="projects_empty" />
              </EmptyListMessage>
            </>
          }
        />
      </BaseView>
    </DashboardPage>
  );
};
