import React, { FC } from 'react';
import { Button, DialogContentText, Typography } from '@mui/material';
import { T } from '@tolgee/react';
import { PlanLimitPopoverWrapperProps } from './generic/PlanLimitPopoverWrapper';
import { GenericPlanLimitPopover } from './generic/GenericPlanLimitPopover';
import { useApiQuery } from 'tg.service/http/useQueryApi';
import { getSelfHostedProgressData } from '../getSelfHostedProgressData';

type SelfHostedPlanLimitPopoverProps = PlanLimitPopoverWrapperProps;

export const PlanLimitPopoverSelfHosted: FC<
  React.PropsWithChildren<SelfHostedPlanLimitPopoverProps>
> = ({ open, onClose }) => {
  const usageLoadable = useApiQuery({
    url: '/v2/ee-current-subscription-usage',
    method: 'get',
    options: {
      enabled: open,
      refetchOnMount: true,
    },
    fetchOptions: {
      disableAutoErrorHandle: true,
    },
  });

  const progressData =
    usageLoadable.data &&
    getSelfHostedProgressData({ usage: usageLoadable.data });

  return (
    <GenericPlanLimitPopover
      onClose={onClose}
      open={open}
      isPayAsYouGo={usageLoadable.data?.isPayAsYouGo}
      progressData={progressData}
      loading={usageLoadable.isLoading}
      additionalContent={
        progressData?.wordsProgress?.isInUse && (
          <>
            <DialogContentText data-cy="plan-limit-dialog-self-hosted-words">
              <T keyName="plan_limit_dialog_self_hosted_words" />
            </DialogContentText>
            <Typography variant="caption" color="text.secondary">
              <T keyName="self_hosted_words_usage_reported_periodically" />
            </Typography>
          </>
        )
      }
      actionButton={
        progressData?.wordsProgress?.isInUse && (
          <Button
            data-cy="plan-limit-dialog-contact-us"
            color="primary"
            href="mailto:info@tolgee.io"
          >
            <T keyName="plan_limit_dialog_contact_us" />
          </Button>
        )
      }
    />
  );
};
