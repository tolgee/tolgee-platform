import { Button, DialogContentText } from '@mui/material';
import { T } from '@tolgee/react';
import { useHistory } from 'react-router-dom';

import { LINKS, PARAMS } from 'tg.constants/links';
import {
  useOrganizationUsage,
  usePreferredOrganization,
} from 'tg.globalContext/helpers';
import LoadingButton from 'tg.component/common/form/LoadingButton';
import { getProgressData } from '../component/getProgressData';
import { GenericPlanLimitPopover } from './generic/GenericPlanLimitPopover';
import { useWordsAutoUpgrade } from './useWordsAutoUpgrade';
import React from 'react';

type Props = {
  onClose: () => void;
  open: boolean;
};

export const PlanLimitPopoverCloud: React.FC<
  React.PropsWithChildren<Props>
> = ({ open, onClose }) => {
  const { preferredOrganization } = usePreferredOrganization();
  const { usage, planLimitErrorCode } = useOrganizationUsage();
  const isOwner = preferredOrganization?.currentUserRole === 'OWNER';
  const history = useHistory();

  const progressData = usage && getProgressData({ usage });

  // The rejected write is not persisted, so the reported usage does not show the overshoot that
  // caused it. Only the error code says which limit was hit.
  const wordsExhausted = planLimitErrorCode === 'plan_word_limit_exceeded';

  const wordsAutoUpgrade = useWordsAutoUpgrade({
    enabled: open && isOwner,
    wordsExhausted,
  });

  const handleConfirm = () => {
    onClose();
    history.push(
      LINKS.ORGANIZATION_BILLING.build({
        [PARAMS.ORGANIZATION_SLUG]: preferredOrganization!.slug,
      })
    );
  };

  return (
    <GenericPlanLimitPopover
      onClose={onClose}
      open={open}
      isPayAsYouGo={usage?.isPayAsYouGo}
      progressData={progressData}
      usageUnavailable={!usage}
      additionalContent={
        <>
          {wordsAutoUpgrade.available && (
            <DialogContentText data-cy="plan-limit-dialog-words-auto-upgrade-hint">
              <T keyName="plan_limit_dialog_words_auto_upgrade_hint" />
            </DialogContentText>
          )}
          {wordsAutoUpgrade.ineffective &&
            wordsAutoUpgrade.reason === 'largestTier' && (
              <DialogContentText data-cy="plan-limit-dialog-words-largest-tier">
                <T keyName="plan_limit_dialog_words_largest_tier" />
              </DialogContentText>
            )}
          {wordsAutoUpgrade.ineffective &&
            wordsAutoUpgrade.reason === 'scheduledChange' && (
              <DialogContentText data-cy="plan-limit-dialog-words-scheduled-change">
                <T keyName="plan_limit_dialog_words_scheduled_change" />
              </DialogContentText>
            )}
          {wordsAutoUpgrade.ineffective &&
            wordsAutoUpgrade.reason === 'other' && (
              <DialogContentText data-cy="plan-limit-dialog-words-auto-upgrade-ineffective">
                <T keyName="plan_limit_dialog_words_auto_upgrade_ineffective" />
              </DialogContentText>
            )}
        </>
      }
      actionButton={
        isOwner && (
          <>
            {wordsAutoUpgrade.available && (
              <LoadingButton
                data-cy="plan-limit-dialog-enable-auto-upgrade"
                color="primary"
                loading={wordsAutoUpgrade.isEnabling}
                onClick={() => wordsAutoUpgrade.enable(onClose)}
              >
                <T keyName="plan_limit_dialog_enable_auto_upgrade" />
              </LoadingButton>
            )}
            {wordsAutoUpgrade.ineffective &&
              wordsAutoUpgrade.reason === 'largestTier' && (
                <Button
                  data-cy="plan-limit-dialog-contact-us"
                  color="primary"
                  href="mailto:info@tolgee.io"
                >
                  <T keyName="plan_limit_dialog_contact_us" />
                </Button>
              )}
            <Button
              data-cy="global-confirmation-confirm"
              color="primary"
              onClick={handleConfirm}
            >
              <T keyName="plan_limit_dialog_go_to_billing" />
            </Button>
          </>
        )
      }
    />
  );
};
