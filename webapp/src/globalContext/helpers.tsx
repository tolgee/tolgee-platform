import { Feature, QaCheckType } from 'tg.service/apiSchemaTypes';
import { hasSupportChat } from 'tg.fixtures/supportChat';

import { useGlobalActions, useGlobalContext } from './GlobalContext';

export const useConfig = () =>
  useGlobalContext((c) => c.initialData.serverConfiguration);

export const useUser = () => useGlobalContext((c) => c.initialData.userInfo);

export const useIsGuest = () => useGlobalContext((c) => !c.auth.allowPrivate);

export const useRegistrationAllowed = () =>
  useGlobalContext(
    (c) =>
      (c.initialData.serverConfiguration.allowRegistrations ||
        c.auth.allowRegistration) &&
      c.initialData.serverConfiguration.nativeEnabled
  );

export const useIsEmailVerified = () =>
  useGlobalContext((c) => c.isEmailVerified);

export const useHasCommunityContributions = () =>
  useGlobalContext((c) => c.initialData.hasCommunityContributions);

export const useHasPublicContribution = () =>
  useGlobalContext((c) => c.initialData.hasPublicContribution);

export const useEmailAwaitingVerification = () =>
  useGlobalContext((c) => c.initialData.userInfo?.emailAwaitingVerification);

export const useIsAdminAccessBlocked = () =>
  useGlobalContext((c) =>
    Boolean(c.initialData.authInfo?.isAdminAccessBlocked)
  );

const useUsableServerRole = () =>
  useGlobalContext((c) =>
    c.initialData.authInfo?.isAdminAccessBlocked
      ? undefined
      : c.initialData.userInfo?.globalServerRole
  );

export const useIsAdmin = () => useUsableServerRole() === 'ADMIN';

export const useIsSupporter = () => useUsableServerRole() === 'SUPPORTER';

export const useIsAdminOrSupporter = () => {
  const role = useUsableServerRole();
  return role === 'ADMIN' || role === 'SUPPORTER';
};

export const useIsBeingImpersonated = () =>
  useGlobalContext((c) => Boolean(c.auth.adminToken));

export const useIsSsoMigrationRequired = () =>
  useGlobalContext(
    (c) =>
      c.initialData.ssoInfo?.force &&
      c.initialData.userInfo?.accountType !== 'MANAGED'
  );

export const usePreferredOrganization = () => {
  const { updatePreferredOrganization } = useGlobalActions();
  const preferredOrganization = useGlobalContext(
    (c) => c.initialData.preferredOrganization
  );
  const isFetching = useGlobalContext((c) => c.initialData.isFetching);

  return {
    preferredOrganization,
    updatePreferredOrganization,
    isFetching,
  };
};

export const useIsOrganizationOwnerOrMaintainer = () => {
  const { preferredOrganization } = usePreferredOrganization();
  const role = preferredOrganization?.currentUserRole;
  return ['OWNER', 'MAINTAINER'].includes(role || '');
};

export const useOrganizationUsage = () => {
  return useGlobalContext((v) => v.organizationUsage!);
};

export const useQaCategories = () =>
  useGlobalContext((c) => c.initialData.qaCheckCategories ?? EMPTY_LIST);

export const useQaCheckTypes = (): QaCheckType[] => {
  const categories = useQaCategories();
  return categories.flatMap((c) => c.checkTypes);
};

export const useEnabledFeatures = () => {
  const features =
    useGlobalContext(
      (c) => c.initialData.preferredOrganization?.enabledFeatures
    ) || EMPTY_LIST;

  return {
    features,
    isEnabled(feature: Feature) {
      return features.includes(feature);
    },
  };
};

export const useHasSupportChat = () => {
  const limitedView = useGlobalContext(
    (c) => c.initialData.preferredOrganization?.limitedView
  );
  const { features } = useEnabledFeatures();

  return hasSupportChat({ limitedView, features });
};

export const useCanCreateProject = () => {
  const { preferredOrganization } = usePreferredOrganization();
  const isOrganizationOwnerOrMaintainer = useIsOrganizationOwnerOrMaintainer();
  const isAdmin = useIsAdmin();

  if (!preferredOrganization) {
    return false;
  }

  return isOrganizationOwnerOrMaintainer || isAdmin;
};

const EMPTY_LIST = [];
