import { Link } from '@mui/material';
import { T } from '@tolgee/react';

import { useDateFormatter } from 'tg.hooks/useLocale';
import { components } from 'tg.service/apiSchema.generated';

type TokenModel = components['schemas']['GitAccessTokenModel'];

export const GitTokenInfo = ({
  token,
  onChange,
}: {
  token: TokenModel;
  onChange: () => void;
}) => {
  const formatDate = useDateFormatter();
  const change = (
    <Link
      component="button"
      type="button"
      onClick={onChange}
      sx={{ verticalAlign: 'baseline' }}
      data-cy="git-connect-change-token"
    />
  );
  if (!token.expiresAt) {
    return (
      <T
        keyName="git_connect_token_info"
        params={{ name: token.name, change }}
      />
    );
  }
  return (
    <T
      keyName="git_connect_token_info_expiring"
      params={{
        name: token.name,
        date: formatDate(token.expiresAt, { dateStyle: 'medium' }),
        change,
      }}
    />
  );
};
