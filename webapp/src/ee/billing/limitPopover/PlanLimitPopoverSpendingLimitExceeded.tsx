import {
  Button,
  DialogActions,
  DialogContent,
  DialogContentText,
  DialogTitle,
  styled,
} from '@mui/material';
import { T } from '@tolgee/react';
import { useHistory } from 'react-router-dom';

import { LINKS, PARAMS } from 'tg.constants/links';
import {
  useConfig,
  useOrganizationUsage,
  usePreferredOrganization,
} from 'tg.globalContext/helpers';
import { SpendingLimitExceededDescription } from 'tg.component/security/SignUp/SpendingLimitExceededDesciption';
import { PlanLimitPopoverWrapper } from './generic/PlanLimitPopoverWrapper';
import { getSpendingLimitPopoverVariant } from 'tg.ee.module/billing/limitPopover/spendingLimitPopoverVariant';

const StyledDialogContent = styled(DialogContent)`
  display: grid;
  gap: 16px;
  max-width: 500px;
`;

type Props = {
  onClose: () => void;
  open: boolean;
};

export const PlanLimitPopoverSpendingLimitExceeded: React.FC<
  React.PropsWithChildren<Props>
> = ({ open, onClose }) => {
  const config = useConfig();
  const history = useHistory();
  const { preferredOrganization } = usePreferredOrganization();
  const { spendingLimitErrorCode } = useOrganizationUsage();

  const variant = getSpendingLimitPopoverVariant({
    billingEnabled: config.billing.enabled,
    organizationRole: preferredOrganization?.currentUserRole,
    errorCode: spendingLimitErrorCode,
  });

  function getDescription() {
    if (variant === 'changeLimit') {
      return (
        <T
          keyName="spending_limit_dialog_description_mt_credits_owner"
          defaultValue="Your organization has reached its monthly MT credits spending limit. You can change it in Billing settings."
        />
      );
    }
    if (variant === 'askOwner') {
      return (
        <T
          keyName="spending_limit_dialog_description_mt_credits_member"
          defaultValue="Your organization has reached its monthly MT credits spending limit. Ask an organization owner to change it in Billing settings."
        />
      );
    }
    return <SpendingLimitExceededDescription />;
  }

  const handleChangeLimit = () => {
    onClose();
    history.push(
      LINKS.ORGANIZATION_BILLING.build({
        [PARAMS.ORGANIZATION_SLUG]: preferredOrganization!.slug,
      })
    );
  };

  return (
    <PlanLimitPopoverWrapper
      open={open}
      onClose={onClose}
      data-cy="spending-limit-exceeded-popover"
    >
      <DialogTitle id="alert-dialog-title">
        {<T keyName="spending_limit_dialog_title" />}
      </DialogTitle>
      <StyledDialogContent>
        <DialogContentText id="alert-dialog-description">
          {getDescription()}
        </DialogContentText>
      </StyledDialogContent>

      <DialogActions>
        <Button
          data-cy="spending-limit-dialog-close"
          onClick={onClose}
          type="button"
          color="secondary"
        >
          <T keyName="spending_limit_dialog_close" />
        </Button>
        {variant === 'changeLimit' && (
          <Button
            data-cy="spending-limit-dialog-change-limit"
            onClick={handleChangeLimit}
            color="primary"
            variant="contained"
          >
            <T
              keyName="spending_limit_dialog_change_limit"
              defaultValue="Change limit"
            />
          </Button>
        )}
      </DialogActions>
    </PlanLimitPopoverWrapper>
  );
};
