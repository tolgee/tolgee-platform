import React from 'react';
import { Alert, Box } from '@mui/material';

import { AppField } from 'tg.component/apps/AppField';
import { T } from '@tolgee/react';

import { ClipboardCopyInput } from 'tg.component/common/ClipboardCopyInput';

type DeliveryOutcome = {
  attempted: boolean;
  delivered: boolean;
  error?: string;
};

type Props = {
  clientId?: string;
  clientSecret?: string;
  webhookSecret?: string;
  delivery?: DeliveryOutcome;
  dataCy: string;
  /** The caller renders its own combined status message instead. */
  hideStatusBanner?: boolean;
  deliveryFailedSeverity?: 'warning' | 'info';
};

const Field = ({
  label,
  value,
  dataCy,
}: {
  label: React.ReactNode;
  value: string;
  dataCy: string;
}) => (
  <Box mb={1.5}>
    <AppField label={label}>
      <Box data-cy={dataCy} data-sentry-mask="">
        <ClipboardCopyInput value={value} />
      </Box>
    </AppField>
  </Box>
);

export const AppCredentialsDisclosure = ({
  clientId,
  clientSecret,
  webhookSecret,
  delivery,
  dataCy,
  hideStatusBanner,
  deliveryFailedSeverity = 'warning',
}: Props) => {
  const hasClientSecret = Boolean(clientSecret);

  return (
    <Box data-cy={dataCy}>
      {hideStatusBanner ? null : delivery?.delivered ? (
        <Alert
          severity="success"
          sx={{ mb: 2 }}
          data-cy="app-credentials-delivered"
        >
          {hasClientSecret ? (
            <T
              keyName="app_credentials_delivered"
              defaultValue="The app received these automatically, so you don't have to copy anything. The client secret is shown here once in case you keep your own record."
            />
          ) : (
            <T
              keyName="app_credentials_delivered_webhook_only"
              defaultValue="The app received it automatically, so you don't have to copy anything. You can reveal it again later from the app's Security section."
            />
          )}
        </Alert>
      ) : delivery?.attempted ? (
        <Alert
          severity={deliveryFailedSeverity}
          sx={{ mb: 2 }}
          data-cy="app-credentials-delivery-failed"
        >
          <T
            keyName="app_credentials_delivery_failed"
            defaultValue="The app didn't accept the credentials automatically, so you'll need to give them to the app by hand. Copy them now, or rotate them later once the app is reachable."
          />
        </Alert>
      ) : hasClientSecret ? (
        <Alert
          severity="warning"
          sx={{ mb: 2 }}
          data-cy="app-credentials-copy-now"
        >
          <T
            keyName="app_credentials_shown_once_warning"
            defaultValue="Copy the client secret now. It is shown only once and cannot be retrieved again. Store it like a password."
          />
        </Alert>
      ) : (
        <Alert
          severity="info"
          sx={{ mb: 2 }}
          data-cy="app-credentials-copy-now"
        >
          <T
            keyName="app_credentials_webhook_only_notice"
            defaultValue="Copy the new secret into your app, or reveal it again later from the app's Security section."
          />
        </Alert>
      )}

      {clientId && (
        <Field
          label={
            <T
              keyName="app_credentials_client_id_label"
              defaultValue="Client ID"
            />
          }
          value={clientId}
          dataCy="app-credentials-client-id"
        />
      )}

      {clientSecret && (
        <Field
          label={
            <T
              keyName="app_credentials_client_secret_label"
              defaultValue="Client secret"
            />
          }
          value={clientSecret}
          dataCy="app-credentials-client-secret"
        />
      )}

      {webhookSecret && (
        <Field
          label={
            <T
              keyName="app_credentials_webhook_secret_label"
              defaultValue="Webhook signing secret"
            />
          }
          value={webhookSecret}
          dataCy="app-credentials-webhook-secret"
        />
      )}
    </Box>
  );
};
