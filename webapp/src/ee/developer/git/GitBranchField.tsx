import { ReactNode } from 'react';
import { Autocomplete } from '@mui/material';
import { useTranslate } from '@tolgee/react';

import { TextField } from 'tg.component/common/TextField';

type Props = {
  label?: ReactNode;
  branches: string[];
  /** Empty while no branch is chosen. */
  value: string;
  onChange: (branch: string) => void;
  disabled?: boolean;
};

export const GitBranchField = ({
  label,
  branches,
  value,
  onChange,
  disabled,
}: Props) => {
  const { t } = useTranslate();

  return (
    <Autocomplete
      size="small"
      disableClearable
      disabled={disabled}
      options={branches}
      // The field cannot be cleared, so its type knows no empty value; it still starts empty.
      value={(value || null) as string}
      onChange={(_, branch) => onChange(branch)}
      noOptionsText={t('global_nothing_found')}
      renderOption={(props, branch) => (
        <li
          {...props}
          key={branch}
          style={{ overflowWrap: 'anywhere' }}
          data-cy="git-branch-select-item"
          data-cy-branch={branch}
        >
          {branch}
        </li>
      )}
      data-cy="git-branch-select"
      data-cy-branch={value}
      renderInput={(params) => (
        <TextField {...params} label={label} minHeight={false} />
      )}
    />
  );
};
