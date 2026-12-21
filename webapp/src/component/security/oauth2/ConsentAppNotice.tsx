import React from 'react';
import { T } from '@tolgee/react';
import { Alert, Box } from '@mui/material';

import { components } from 'tg.service/apiSchema.generated';
import { ConsentClientIdentity } from 'tg.component/security/oauth2/ConsentClientIdentity';

type ConsentInfo = components['schemas']['ConsentInfoModel'];

type Props = {
  info: ConsentInfo;
  unverified: boolean;
};

/**
 * No `client_id` can prove who opened the request: a loopback redirect goes to whatever bound the port, and a link to
 * a real app's sign-in can be sent by someone else. The user who started it is the only one able to tell.
 */
export const ConsentAppNotice: React.FC<Props> = ({ info, unverified }) => {
  if (unverified) {
    return (
      <Box data-cy="oauth2-consent-unverified" sx={{ mb: 2 }}>
        <Alert severity="warning" data-cy="oauth2-consent-unverified-warning">
          <UnverifiedWarningText info={info} />
        </Alert>
        <ConsentClientIdentity
          clientOrigin={info.clientOrigin}
          appName={info.appName}
        />
      </Box>
    );
  }
  return (
    <Box sx={{ mb: 2 }}>
      <Alert severity="info" data-cy="oauth2-consent-destination">
        <VerifiedNoticeText info={info} />
      </Alert>
      <ConsentClientIdentity clientOrigin={info.clientOrigin} />
    </Box>
  );
};

const UnverifiedWarningText: React.FC<{ info: ConsentInfo }> = ({ info }) => {
  if (info.redirectsToLocalApp) {
    return (
      <span data-cy="oauth2-consent-local-app">
        <T keyName="oauth2_consent_unverified_local" />
      </span>
    );
  }
  if (info.redirectHost) {
    return (
      <span
        data-cy="oauth2-consent-destination-site"
        data-cy-host={info.redirectHost}
      >
        <T
          keyName="oauth2_consent_unverified_site"
          params={{ host: info.redirectHost }}
        />
      </span>
    );
  }
  return <T keyName="oauth2_consent_unverified_warning" />;
};

const VerifiedNoticeText: React.FC<{ info: ConsentInfo }> = ({ info }) => {
  if (info.redirectsToLocalApp) {
    return (
      <span data-cy="oauth2-consent-local-app">
        <T keyName="oauth2_consent_notice_local" />
      </span>
    );
  }
  if (info.redirectHost) {
    return (
      <span
        data-cy="oauth2-consent-destination-site"
        data-cy-host={info.redirectHost}
      >
        <T
          keyName="oauth2_consent_notice_site"
          params={{ host: info.redirectHost }}
        />
      </span>
    );
  }
  return <T keyName="oauth2_consent_started_yourself_notice" />;
};
