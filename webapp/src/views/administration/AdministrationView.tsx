import { Switch } from 'react-router-dom';

import { PrivateRoute } from 'tg.component/common/PrivateRoute';
import { LINKS } from 'tg.constants/links';
import { AdministrationOrganizations } from './AdministrationOrganizations';
import { AdministrationUsers } from './AdministrationUsers';
import { AdminAccessBlockedView } from 'tg.views/administration/AdminAccessBlockedView';

import { routes } from 'tg.ee';
import { useIsAdminAccessBlocked } from 'tg.globalContext/helpers';
import { useUrlSearchState } from 'tg.hooks/useUrlSearchState';

export const AdministrationView = () => {
  const isAdminAccessBlocked = useIsAdminAccessBlocked();
  const [search, setSearch] = useUrlSearchState('search');

  if (isAdminAccessBlocked) {
    return <AdminAccessBlockedView />;
  }

  return (
    <>
      <Switch>
        <PrivateRoute exact path={LINKS.ADMINISTRATION_ORGANIZATIONS.template}>
          <AdministrationOrganizations
            search={search as string}
            setSearch={setSearch}
          />
        </PrivateRoute>
        <PrivateRoute exact path={LINKS.ADMINISTRATION_USERS.template}>
          <AdministrationUsers
            search={search as string}
            setSearch={setSearch}
          />
        </PrivateRoute>
      </Switch>
      <routes.Administration />
    </>
  );
};
