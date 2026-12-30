import { useState } from 'react';
import { Badge, Divider, IconButton, Menu, Tooltip } from '@mui/material';
import { FilterLines } from '@untitled-ui/icons-react';
import { T, useTranslate } from '@tolgee/react';
import { SubmenuItem } from 'tg.component/SubmenuItem';
import { CompactMenuItem } from 'tg.component/ListComponents';
import { useLanguagesContent } from 'tg.component/common/form/LanguagesSelect/useLanguagesContent';
import {
  ActivityFilter,
  DEFAULT_ACTIVITY_FILTER,
  useActivityFilter,
} from 'tg.views/projects/activityStream/useActivityFilter';
import {
  renderListFilter,
  renderTreeFilter,
} from 'tg.views/projects/activityStream/ActivityFilterOptions';

const SUBMENU_MAX_WIDTH = 400;
const WINDOW_MARGIN = 16;

type SubmenuKey = 'people' | 'events' | 'languages';

type Submenu = { key: SubmenuKey; anchorEl: HTMLElement; fitsRight: boolean };

type Props = {
  value: ActivityFilter;
  onChange: (value: ActivityFilter) => void;
  filterState: ReturnType<typeof useActivityFilter>;
  onOpen: () => void;
};

export const ActivityMiniFilter = ({
  value,
  onChange,
  filterState,
  onOpen,
}: Props) => {
  const { t } = useTranslate();
  const [anchorEl, setAnchorEl] = useState<HTMLElement | null>(null);
  const [submenu, setSubmenu] = useState<Submenu>();

  const languagesContent = useLanguagesContent({
    ...filterState.languages,
    disabledLanguages: undefined,
    enableEmpty: true,
    context: 'translations',
  });

  const submenuItemProps = (key: SubmenuKey) => ({
    open: submenu?.key === key,
    'aria-haspopup': 'menu' as const,
    onClick: (e: React.MouseEvent<HTMLElement>) => {
      const { right } = e.currentTarget.getBoundingClientRect();
      setSubmenu({
        key,
        anchorEl: e.currentTarget,
        fitsRight:
          window.innerWidth - right >= SUBMENU_MAX_WIDTH + WINDOW_MARGIN,
      });
    },
  });

  const submenuProps = (key: SubmenuKey) => ({
    open: submenu?.key === key,
    anchorEl: submenu?.anchorEl,
    onClose: () => setSubmenu(undefined),
    anchorOrigin: {
      vertical: 'top' as const,
      horizontal: submenu?.fitsRight ? ('right' as const) : ('left' as const),
    },
    transformOrigin: {
      vertical: 'top' as const,
      horizontal: submenu?.fitsRight ? ('left' as const) : ('right' as const),
    },
    slotProps: {
      paper: {
        sx: { maxHeight: 420, minWidth: 220, maxWidth: SUBMENU_MAX_WIDTH },
      },
    },
  });

  return (
    <>
      <Tooltip title={t('activity_filter_tooltip')}>
        <Badge
          color="primary"
          variant="dot"
          invisible={!filterState.isActive}
          overlap="circular"
        >
          <IconButton
            aria-label={t('activity_filter_tooltip')}
            aria-haspopup="menu"
            onClick={(e) => {
              setAnchorEl(e.currentTarget);
              onOpen();
            }}
            data-cy="activity-mini-filter-button"
          >
            <FilterLines />
          </IconButton>
        </Badge>
      </Tooltip>
      <Menu
        anchorEl={anchorEl}
        open={Boolean(anchorEl)}
        onClose={() => {
          setAnchorEl(null);
          setSubmenu(undefined);
        }}
        anchorOrigin={{ vertical: 'bottom', horizontal: 'right' }}
        transformOrigin={{ vertical: 'top', horizontal: 'right' }}
        slotProps={{ paper: { sx: { minWidth: 220 } } }}
      >
        {filterState.users && (
          <SubmenuItem
            label={<T keyName="activity_filter_people" />}
            selected={Boolean(value.users.length)}
            {...submenuItemProps('people')}
          />
        )}
        <SubmenuItem
          label={<T keyName="activity_filter_events" />}
          selected={Boolean(value.activities.length)}
          {...submenuItemProps('events')}
          data-cy="activity-mini-filter-events"
        />
        <SubmenuItem
          label={<T keyName="activity_filter_languages" />}
          selected={Boolean(value.languages.length)}
          {...submenuItemProps('languages')}
        />
        {filterState.isActive && <Divider />}
        {filterState.isActive && (
          <CompactMenuItem
            onClick={() => onChange(DEFAULT_ACTIVITY_FILTER)}
            data-cy="activity-mini-filter-clear"
          >
            <T keyName="activity_filter_clear" />
          </CompactMenuItem>
        )}
      </Menu>

      <Menu {...submenuProps('people')}>
        {filterState.users && renderListFilter(filterState.users)}
      </Menu>
      <Menu {...submenuProps('events')}>
        {renderTreeFilter(filterState.activities)}
      </Menu>
      <Menu {...submenuProps('languages')}>{languagesContent}</Menu>
    </>
  );
};
