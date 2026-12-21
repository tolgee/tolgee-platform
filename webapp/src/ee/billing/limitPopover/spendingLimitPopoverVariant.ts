type Props = {
  billingEnabled: boolean;
  organizationRole?: string;
  errorCode?: string;
};

export type SpendingLimitPopoverVariant =
  | 'changeLimit'
  | 'askOwner'
  | 'contactSupport';

export const getSpendingLimitPopoverVariant = ({
  billingEnabled,
  organizationRole,
  errorCode,
}: Props): SpendingLimitPopoverVariant => {
  const isOwnerChangeableLimit =
    billingEnabled && errorCode === 'credit_spending_limit_exceeded';
  if (!isOwnerChangeableLimit) {
    return 'contactSupport';
  }
  if (organizationRole === 'OWNER') {
    return 'changeLimit';
  }
  return 'askOwner';
};
