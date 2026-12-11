import React from 'react';
import { T } from '@tolgee/react';
import { Alert } from '@mui/material';

type Props = {
  redirectsToLocalApp: boolean;
  redirectHost?: string;
};

/**
 * No `client_id` can prove who opened the request: a loopback redirect goes to whatever bound the port, and a link to
 * a real app's sign-in can be sent by someone else. The user who started it is the only one able to tell.
 */
export const ConsentDestinationNotice: React.FC<Props> = ({
  redirectsToLocalApp,
  redirectHost,
}) => {
  return (
    <Alert severity="info" data-cy="oauth2-consent-destination" sx={{ mb: 2 }}>
      {redirectsToLocalApp && (
        <div data-cy="oauth2-consent-local-app">
          <T
            keyName="oauth2_consent_destination_local"
            defaultValue="The access will be handed to an application running on this computer."
          />
        </div>
      )}
      {!redirectsToLocalApp && redirectHost && (
        <div data-cy="oauth2-consent-destination-site">
          <T
            keyName="oauth2_consent_destination_site"
            defaultValue="The access will be sent to {host}."
            params={{ host: redirectHost }}
          />
        </div>
      )}
      <div>
        <T
          keyName="oauth2_consent_started_yourself_notice"
          defaultValue="Continue only if you started this sign-in yourself."
        />
      </div>
    </Alert>
  );
};
