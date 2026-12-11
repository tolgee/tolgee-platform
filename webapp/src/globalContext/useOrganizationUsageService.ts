import { useEffect, useState } from 'react';
import { components } from 'tg.service/apiSchema.generated';
import { useApiQuery } from 'tg.service/http/useQueryApi';
import { isAtLeastMemberOrgRole } from 'tg.fixtures/organizationRole';

type OrganizationModel = components['schemas']['OrganizationModel'];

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
  const [spendingLimitErrors, setSpendingLimitErrors] = useState(0);
  const [spendingLimitErrorCode, setSpendingLimitErrorCode] =
    useState<string>();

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

  const incrementSpendingLimitErrors = (code?: string) => {
    setSpendingLimitErrorCode(code);
    setSpendingLimitErrors((v) => v + 1);
  };

  /**
   * For MT credit error, we want to show the error only once.
   * We don't want to disturb the translators that much with the error.
   */
  const increaseCreditPlanLimitErrors = () => {
    // Not a word limit: PlanLimitPopoverCloud reads this code to decide whether to offer the
    // word auto-upgrade, and it is never reset on its own.
    setPlanLimitErrorCode(undefined);
    setPlanLimitErrors((v) => {
      if (v > 0) {
        return v;
      }
      return v + 1;
    });
  };

  /**
   * For MT credit error, we want to show the error only once.
   * We don't want to disturb the translators that much with the error.
   */
  const increaseCreditSpendingLimitErrors = () => {
    setSpendingLimitErrorCode('credit_spending_limit_exceeded');
    setSpendingLimitErrors((v) => {
      if (v > 0) {
        return v;
      }
      return v + 1;
    });
  };

  const refetchUsage = () => {
    if (usageEnabled) {
      usageLoadable.refetch();
    }
  };

  useEffect(() => {
    if (planLimitErrors || spendingLimitErrors) {
      refetchUsage();
    }
  }, [planLimitErrors, spendingLimitErrors]);

  return {
    state: {
      usage,
      planLimitErrors,
      planLimitErrorCode,
      spendingLimitErrors,
      spendingLimitErrorCode,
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
