import React from 'react';
import { MenuItemProps, Tooltip } from '@mui/material';
import { HelpCircle } from '@untitled-ui/icons-react';
import { FilterItem } from 'tg.views/projects/translations/TranslationFilters/FilterItem';

type Props = Omit<MenuItemProps, 'selected'> & {
  label: string;
  hint?: string;
  checked: boolean;
  indeterminate?: boolean;
  indented?: boolean;
  indicator?: React.ReactNode;
  selected?: boolean;
};

export const ActivityFilterItem = React.forwardRef<HTMLLIElement, Props>(
  function ActivityFilterItem(
    { label, hint, checked, indeterminate, selected: _, ...other },
    ref
  ) {
    const item = (
      <FilterItem
        ref={ref}
        {...other}
        selected={checked}
        indeterminate={indeterminate}
        role={other.role === 'option' ? 'option' : 'menuitemcheckbox'}
        aria-selected={other.role === 'option' ? checked : undefined}
        aria-checked={indeterminate ? 'mixed' : checked}
        label={
          hint ? (
            <>
              {label} <HelpCircle width={15} height={15} aria-hidden />
            </>
          ) : (
            label
          )
        }
      />
    );
    if (!hint) return item;
    return (
      <Tooltip title={hint} describeChild disableInteractive placement="right">
        {item}
      </Tooltip>
    );
  }
);
