import React from 'react';
import { Divider, IconButton } from '@mui/material';
import { ChevronDown } from '@untitled-ui/icons-react';
import { ActivityFilterItem } from 'tg.views/projects/activityStream/ActivityFilterItem';

export type FilterPreset = {
  id: string;
  label: string;
  checked: boolean;
  indeterminate?: boolean;
  onToggle: () => void;
};

export type ListFilter = {
  value: string[];
  onChange: (value: string[]) => void;
  summary: string;
  presets: FilterPreset[];
  options: { value: string; label: string }[];
};

export type TreeGroup = {
  value: string;
  label: string;
  children: TreeOption[];
};

type TreeOption = {
  value: string;
  label: string;
  hint?: string;
  types: string[];
};

export type TreeFilter = {
  value: string[];
  onChange: (value: string[]) => void;
  summary: string;
  presets: FilterPreset[];
  groups: TreeGroup[];
  expanded: string[];
  onToggleExpanded: (group: string) => void;
};

export const renderListFilter = ({
  value,
  onChange,
  options,
  presets,
}: ListFilter) => [
  ...renderPresets(presets),
  ...options.map((option) => (
    <ActivityFilterItem
      key={option.value}
      label={option.label}
      checked={value.includes(option.value)}
      onClick={() => onChange(toggle(value, [option.value]))}
      data-cy="activity-filter-option"
      data-cy-option={option.value}
    />
  )),
];

export const renderTreeFilter = (filter: TreeFilter) => [
  ...renderPresets(filter.presets),
  ...filter.groups.flatMap((group) => renderGroup(group, filter)),
];

const renderPresets = (presets: FilterPreset[]) => [
  ...presets.map((preset) => (
    <ActivityFilterItem
      key={`preset-${preset.id}`}
      label={preset.label}
      checked={preset.checked}
      indeterminate={preset.indeterminate}
      onClick={preset.onToggle}
      data-cy="activity-filter-preset"
      data-cy-preset={preset.id}
    />
  )),
  <Divider key="divider" />,
];

const renderGroup = (
  group: TreeGroup,
  { value, onChange, expanded, onToggleExpanded }: TreeFilter
) => {
  const types = group.children.flatMap((c) => c.types);
  const expandable = group.children.length > 1;
  const isOpen = expandable && expanded.includes(group.value);
  const toggleExpanded = () => onToggleExpanded(group.value);

  const handleKeyDown = (e: React.KeyboardEvent) => {
    if (e.key === (isOpen ? 'ArrowLeft' : 'ArrowRight')) toggleExpanded();
  };

  return [
    <ActivityFilterItem
      key={`group-${group.value}`}
      label={group.label}
      hint={expandable ? undefined : group.children[0]?.hint}
      {...getCheckState(value, types)}
      onClick={() => onChange(toggle(value, types))}
      onKeyDown={expandable ? handleKeyDown : undefined}
      aria-expanded={expandable ? isOpen : undefined}
      indicator={
        expandable && <ExpandButton isOpen={isOpen} onToggle={toggleExpanded} />
      }
      data-cy="activity-filter-group"
      data-cy-group={group.value}
    />,
    ...(isOpen ? group.children : []).map((option) => (
      <ActivityFilterItem
        key={option.value}
        label={option.label}
        hint={option.hint}
        {...getCheckState(value, option.types)}
        indented
        onClick={() => onChange(toggle(value, option.types))}
        data-cy="activity-filter-option"
        data-cy-option={option.value}
      />
    )),
  ];
};

const ExpandButton = ({
  isOpen,
  onToggle,
}: {
  isOpen: boolean;
  onToggle: () => void;
}) => (
  <IconButton
    size="small"
    tabIndex={-1}
    aria-hidden
    onClick={(e) => {
      e.stopPropagation();
      onToggle();
    }}
    data-cy="activity-filter-group-expand"
  >
    <ChevronDown
      width={18}
      height={18}
      style={{
        transition: 'transform 0.15s',
        transform: isOpen ? 'rotate(180deg)' : undefined,
      }}
    />
  </IconButton>
);

const toggle = (value: string[], items: string[]) => {
  const rest = value.filter((v) => !items.includes(v));
  return getCheckState(value, items).checked ? rest : [...rest, ...items];
};

const getCheckState = (value: string[], items: string[]) => {
  const count = items.filter((i) => value.includes(i)).length;
  const checked = count === items.length;
  return { checked, indeterminate: !checked && count > 0 };
};
