import { useEffect, useState } from 'react';
import { components } from 'tg.service/apiSchema.generated';
import { useApiQuery } from 'tg.service/http/useQueryApi';
import { isAtLeastMemberOrgRole } from 'tg.fixtures/organizationRole';

type OrganizationModel = components['schemas']['OrganizationModel'];
type ProjectModel = components['schemas']['ProjectModel'];

export type LimitErrorOrganization = {
  slug: string;
  role?: ProjectModel['organizationRole'];
};

export const getLimitErrorOrganization = (
  project: ProjectModel
): LimitErrorOrganization | undefined =>
  project.organizationOwner && {
    slug: project.organizationOwner.slug,
    role: project.organizationRole,
  };

type Props = {
  organization?: OrganizationModel;
  enabled: boolean;
};

export const useOrganizationUsageService = ({
  organization,
  enabled,
}: Props) => {
  const isOrganizationMember = isAtLeastMemberOrgRole(
    organization?.currentUserRole
  );
  const [planLimitErrors, setPlanLimitErrors] = useState(0);
  const [planLimitErrorCode, setPlanLimitErrorCode] = useState<string>();
  const [spendingLimitError, setSpendingLimitError] = useState<{
    count: number;
    code?: string;
    organization?: LimitErrorOrganization;
  }>({ count: 0 });

  const usageEnabled =
    organization?.id !== undefined && enabled && isOrganizationMember;

  const usageLoadable = useApiQuery({
    url: '/v2/organizations/{organizationId}/usage',
    method: 'get',
    path: {
      organizationId: organization?.id || 0,
    },
    fetchOptions: {
      disableAutoErrorHandle: true,
      disableAuthRedirect: true,
      disableErrorNotification: true,
    },
    options: {
      refetchOnMount: false,
      cacheTime: Infinity,
      enabled: usageEnabled,
    },
  });

  const usage = usageEnabled ? usageLoadable.data : undefined;

  const incrementPlanLimitErrors = (code?: string) => {
    setPlanLimitErrorCode(code);
    setPlanLimitErrors((v) => v + 1);
  };

  const incrementSpendingLimitErrors = (
    code?: string,
    organization?: LimitErrorOrganization
  ) => {
    setSpendingLimitError((error) => ({
      count: error.count + 1,
      code,
      organization,
    }));
  };

  /**
   * For MT credit error, we want to show the error only once.
   * We don't want to disturb the translators that much with the error.
   */
  const increaseCreditPlanLimitErrors = () => {
    // Not a word limit: PlanLimitPopoverCloud reads this code to decide whether to offer the
    // word auto-upgrade, and it is never reset on its own.
    setPlanLimitErrorCode(undefined);
    setPlanLimitErrors((v) => Math.max(v, 1));
  };

  /**
   * For MT credit error, we want to show the error only once.
   * We don't want to disturb the translators that much with the error.
   */
  const increaseCreditSpendingLimitErrors = (
    organization?: LimitErrorOrganization
  ) => {
    setSpendingLimitError((error) => {
      if (error.count > 0) {
        return error;
      }
      return {
        count: 1,
        code: 'credit_spending_limit_exceeded',
        organization,
      };
    });
  };

  const refetchUsage = () => {
    if (usageEnabled) {
      usageLoadable.refetch();
    }
  };

  useEffect(() => {
    if (planLimitErrors || spendingLimitError.count) {
      refetchUsage();
    }
  }, [planLimitErrors, spendingLimitError.count]);

  return {
    state: {
      usage,
      planLimitErrors,
      planLimitErrorCode,
      spendingLimitErrors: spendingLimitError.count,
      spendingLimitErrorCode: spendingLimitError.code,
      spendingLimitErrorOrganization: spendingLimitError.organization,
    },
    actions: {
      refetchUsage,
      incrementPlanLimitErrors,
      incrementSpendingLimitErrors,
      increaseCreditPlanLimitErrors,
      increaseCreditSpendingLimitErrors,
    },
  };
};
