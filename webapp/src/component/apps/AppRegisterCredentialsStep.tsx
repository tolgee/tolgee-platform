import React from 'react';
import {
  Button,
  DialogActions,
  DialogContent,
  Typography,
} from '@mui/material';

import { AppCredentialsDisclosure } from 'tg.component/apps/AppCredentialsDisclosure';
import { components } from 'tg.service/apiSchema.generated';

export type AppIssuedCredentials = {
  clientId?: string;
  clientSecret?: string;
  webhookSecret?: string;
  delivery?: components['schemas']['AppDeliveryOutcomeModel'];
};

export const shouldBlockCredentialsDismiss = (
  credentials: AppIssuedCredentials
) => credentials.delivery?.delivered !== true;

type Props = {
  credentials: AppIssuedCredentials;
  intro: React.ReactNode;
  closeLabelWhenDelivered: React.ReactNode;
  closeLabelWhenNotDelivered: React.ReactNode;
  onClose: () => void;
  dataCy: string;
  closeDataCy: string;
};

export const AppRegisterCredentialsStep = ({
  credentials,
  intro,
  closeLabelWhenDelivered,
  closeLabelWhenNotDelivered,
  onClose,
  dataCy,
  closeDataCy,
}: Props) => (
  <>
    <DialogContent>
      <Typography variant="body2" mb={2}>
        {intro}
      </Typography>
      <AppCredentialsDisclosure
        clientId={credentials.clientId}
        clientSecret={credentials.clientSecret}
        webhookSecret={credentials.webhookSecret}
        delivery={credentials.delivery}
        dataCy={dataCy}
      />
    </DialogContent>
    <DialogActions>
      <Button
        data-cy={closeDataCy}
        variant="contained"
        color="primary"
        onClick={onClose}
      >
        {credentials.delivery?.delivered
          ? closeLabelWhenDelivered
          : closeLabelWhenNotDelivered}
      </Button>
    </DialogActions>
  </>
);
