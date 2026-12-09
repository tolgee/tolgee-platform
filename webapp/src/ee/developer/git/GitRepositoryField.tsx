import { Autocomplete, InputAdornment, styled } from '@mui/material';
import { useTranslate } from '@tolgee/react';

import { TextField } from 'tg.component/common/TextField';
import { GitHub } from 'tg.component/CustomIcons';

export type RepositoryOption = { id: number; fullName: string };

const StyledGroup = styled('div')`
  padding: ${({ theme }) => theme.spacing(1, 2, 0.25)};
  ${({ theme }) => theme.typography.caption};
  font-weight: 500;
  color: ${({ theme }) => theme.palette.text.secondary};
`;

const ownerOf = (repository: RepositoryOption) =>
  repository.fullName.split('/')[0];

type Props = {
  repositories: RepositoryOption[];
  /** Empty while no repository is chosen. */
  value: number | '';
  onChange: (repositoryId: number) => void;
  disabled: boolean;
};

/** The repositories of all accounts in one list, grouped by the account. Typing searches the full name. */
export const GitRepositoryField = ({
  repositories,
  value,
  onChange,
  disabled,
}: Props) => {
  const { t } = useTranslate();
  const options = [...repositories].sort((a, b) =>
    a.fullName.localeCompare(b.fullName)
  );

  return (
    <Autocomplete
      size="small"
      disableClearable
      disabled={disabled}
      options={options}
      // The field cannot be cleared, so its type knows no empty value; it still starts empty.
      value={
        (options.find((option) => option.id === value) ??
          null) as RepositoryOption
      }
      onChange={(_, option) => onChange(option.id)}
      isOptionEqualToValue={(option, selected) => option.id === selected.id}
      getOptionLabel={(option) => option.fullName}
      groupBy={ownerOf}
      renderGroup={(group) => (
        <li key={group.key}>
          <StyledGroup>{group.group}</StyledGroup>
          <ul style={{ padding: 0 }}>{group.children}</ul>
        </li>
      )}
      renderOption={(props, option) => (
        <li
          {...props}
          key={option.id}
          data-cy="git-connect-repository-item"
          data-cy-repository={option.fullName}
        >
          {option.fullName.slice(ownerOf(option).length + 1)}
        </li>
      )}
      noOptionsText={t(
        'git_connect_repository_not_found',
        'No repository found'
      )}
      data-cy="git-connect-repository-select"
      renderInput={(params) => (
        <TextField
          {...params}
          label={t('git_connect_repository', 'Repository')}
          placeholder={t(
            'git_connect_repository_placeholder',
            'Select a repository'
          )}
          minHeight={false}
          InputProps={{
            ...params.InputProps,
            startAdornment: (
              <InputAdornment position="start" sx={{ ml: 0.75, mr: 0.25 }}>
                <GitHub width={18} height={18} />
              </InputAdornment>
            ),
          }}
        />
      )}
    />
  );
};
