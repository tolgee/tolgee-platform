import React from 'react';
import { T } from '@tolgee/react';
import { Alert } from '@mui/material';

type Props = {
  unverified: boolean;
  redirectsToLocalApp: boolean;
  redirectHost?: string;
};

/**
 * No `client_id` can prove who opened the request: a loopback redirect goes to whatever bound the port, and a link to
 * a real app's sign-in can be sent by someone else. The user who started it is the only one able to tell.
 */
export const ConsentDestinationNotice: React.FC<Props> = ({
  unverified,
  redirectsToLocalApp,
  redirectHost,
}) => {
  const text = redirectsToLocalApp ? (
    <span data-cy="oauth2-consent-local-app">
      {unverified ? (
        <T
          keyName="oauth2_consent_unverified_local"
          defaultValue="Tolgee hasn't verified this app. The access will be handed to an application running on this computer. Continue only if you started this sign-in yourself, from an app you trust."
        />
      ) : (
        <T
          keyName="oauth2_consent_notice_local"
          defaultValue="The access will be handed to an application running on this computer. Continue only if you started this sign-in yourself."
        />
      )}
    </span>
  ) : redirectHost ? (
    <span data-cy="oauth2-consent-destination-site" data-cy-host={redirectHost}>
      {unverified ? (
        <T
          keyName="oauth2_consent_unverified_site"
          defaultValue="Tolgee hasn't verified this app. The access will be sent to {host}. Continue only if you started this sign-in yourself, from an app you trust."
          params={{ host: redirectHost }}
        />
      ) : (
        <T
          keyName="oauth2_consent_notice_site"
          defaultValue="The access will be sent to {host}. Continue only if you started this sign-in yourself."
          params={{ host: redirectHost }}
        />
      )}
    </span>
  ) : unverified ? (
    <T
      keyName="oauth2_consent_unverified_warning"
      defaultValue="Tolgee hasn't verified this app. Only continue if you opened this request from an app you trust."
    />
  ) : (
    <T
      keyName="oauth2_consent_started_yourself_notice"
      defaultValue="Continue only if you started this sign-in yourself."
    />
  );

  return unverified ? (
    <Alert severity="warning" data-cy="oauth2-consent-unverified-warning">
      {text}
    </Alert>
  ) : (
    <Alert severity="info" data-cy="oauth2-consent-destination">
      {text}
    </Alert>
  );
};
