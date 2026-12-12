import React from 'react';
import { Box, styled } from '@mui/material';

const StyledName = styled('div')`
  overflow-wrap: anywhere;
  unicode-bidi: isolate;
  /* Stacked combining marks render above their line box; without a bound they paint over the warning above. */
  max-height: ${({ theme }) => theme.spacing(6)};
  overflow: hidden;
`;

const StyledOrigin = styled('div')`
  color: ${({ theme }) => theme.palette.text.secondary};
  font-size: ${({ theme }) => theme.typography.body2.fontSize}px;
  overflow-wrap: anywhere;
`;

type Props = {
  clientOrigin?: string;
  appName?: string;
};

/**
 * No logo element: loading an image from the app's own server would tell that server who opened the consent screen
 * and when.
 */
export const ConsentClientIdentity: React.FC<Props> = ({
  clientOrigin,
  appName,
}) => {
  if (!clientOrigin && !appName) {
    return null;
  }
  return (
    <Box sx={{ mt: 2 }}>
      {clientOrigin && (
        <StyledOrigin data-cy="oauth2-consent-origin">
          {clientOrigin}
        </StyledOrigin>
      )}
      {appName && (
        <StyledName data-cy="oauth2-consent-app-name">{appName}</StyledName>
      )}
    </Box>
  );
};
