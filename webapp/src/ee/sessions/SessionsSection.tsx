import { useState } from 'react';
import { Box, styled, Typography } from '@mui/material';
import { T } from '@tolgee/react';
import { Link } from 'react-router-dom';

import { LINKS } from 'tg.constants/links';
import { PaginatedHateoasList } from 'tg.component/common/list/PaginatedHateoasList';
import { useApiQuery } from 'tg.service/http/useQueryApi';
import { SessionListItem } from 'tg.ee.module/sessions/SessionListItem';
import { SessionsListHeader } from 'tg.ee.module/sessions/SessionsListHeader';
import { RevokeAllOtherSessionsButton } from 'tg.ee.module/sessions/RevokeAllOtherSessionsButton';
import { StyledListContainer } from 'tg.ee.module/accountSecurity/accountListRow';

const StyledLink = styled(Link)`
  color: ${({ theme }) => theme.palette.primary.main};
  text-decoration: none;
`;

/** DB-IP City Lite is CC-BY-4.0; using it obliges us to credit it wherever the data is shown. */
const StyledAttribution = styled(Box)`
  margin-top: ${({ theme }) => theme.spacing(1)};
  font-size: ${({ theme }) => theme.typography.caption.fontSize};
  color: ${({ theme }) => theme.palette.text.disabled};

  & a {
    color: inherit;
  }
`;

const StyledHeading = styled(Box)`
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: ${({ theme }) => theme.spacing(2)};
  flex-wrap: wrap;
`;

export const SessionsSection = () => {
  const [page, setPage] = useState(0);

  const list = useApiQuery({
    url: '/v2/user/sessions',
    method: 'get',
    query: {
      size: 20,
      page,
    },
  });

  const hasLocation = list.data?._embedded?.sessions?.some(
    (session) => session.country || session.city
  );

  return (
    <Box mt={4} data-cy="account-security-sessions">
      <StyledHeading>
        <Typography variant="h6">
          <T keyName="sessions-title" defaultValue="Active sessions" />
        </Typography>
        <RevokeAllOtherSessionsButton />
      </StyledHeading>

      <Box sx={{ mt: 1, mb: 2 }}>
        <T
          keyName="sessions-description"
          defaultValue="These are the devices currently signed in to your account. Revoke any session you don't recognize. Sessions don't cover <apiKeysLink>project API keys</apiKeysLink> and <patsLink>Personal Access Tokens</patsLink>, which are managed separately."
          params={{
            apiKeysLink: <StyledLink to={LINKS.USER_API_KEYS.build()} />,
            patsLink: <StyledLink to={LINKS.USER_PATS.build()} />,
          }}
        />
      </Box>

      <StyledListContainer>
        <PaginatedHateoasList
          wrapperComponentProps={{ className: 'listWrapper' }}
          onPageChange={setPage}
          loadable={list}
          listComponentProps={{ subheader: <SessionsListHeader /> }}
          renderItem={(session) => <SessionListItem session={session} />}
        />
      </StyledListContainer>

      {hasLocation && (
        <StyledAttribution>
          <T
            keyName="sessions-geoip-attribution"
            defaultValue="IP geolocation by <link>DB-IP</link>"
            params={{
              link: (
                <a href="https://db-ip.com" target="_blank" rel="noreferrer" />
              ),
            }}
          />
        </StyledAttribution>
      )}
    </Box>
  );
};
