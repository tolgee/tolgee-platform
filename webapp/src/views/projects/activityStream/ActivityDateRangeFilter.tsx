import { useId, useRef, useState } from 'react';
import {
  alpha,
  Box,
  FormControl,
  MenuItem,
  MenuList,
  Popover,
  styled,
} from '@mui/material';
import {
  DateCalendar,
  DateCalendarProps,
  PickersDay,
  PickersDayProps,
} from '@mui/x-date-pickers';
import type {} from '@mui/x-date-pickers/AdapterDateFns';
import { Calendar } from '@untitled-ui/icons-react';
import { useTranslate } from '@tolgee/react';
import { useDateRangeFormatter } from 'tg.hooks/useLocale';
import { addMonths, startOfDay, startOfMonth, subDays } from 'date-fns';
import {
  StyledFilterSelect,
  StyledFilterValue,
} from 'tg.views/projects/activityStream/ActivitySelect';
import {
  addDayToRange,
  DateRangePreset,
  DateRangeValue,
  getCalendarMonths,
} from 'tg.fixtures/dateRange';

const StyledSelect = styled(StyledFilterSelect)`
  & .MuiSelect-select {
    cursor: pointer;
  }
  & .MuiSelect-icon {
    width: 20px;
    height: 20px;
    top: calc(50% - 10px);
    right: 10px;
    color: ${({ theme }) => theme.palette.text.secondary};
  }
`;

const StyledPanel = styled(Box)`
  display: flex;
`;

const StyledPresets = styled(MenuList)`
  min-width: 200px;
  border-right: 1px solid ${({ theme }) => theme.palette.divider1};
`;

const StyledCalendars = styled(Box)`
  display: flex;
  & .MuiDateCalendar-root:first-of-type {
    border-right: 1px solid ${({ theme }) => theme.palette.divider1};
  }
`;

type RangeDayProps = PickersDayProps<Date> & {
  rangeFrom?: number;
  rangeTo?: number;
};

const RangeDay = ({ rangeFrom, rangeTo, ...props }: RangeDayProps) => {
  const time = startOfDay(props.day).getTime();
  const isEdge = time === rangeFrom || time === rangeTo;
  const inside =
    rangeFrom !== undefined &&
    rangeTo !== undefined &&
    time > rangeFrom &&
    time < rangeTo;
  return (
    <PickersDay
      {...props}
      selected={isEdge}
      sx={
        inside
          ? {
              backgroundColor: (theme) =>
                alpha(theme.palette.primary.light, 0.2),
              borderRadius: 0,
            }
          : undefined
      }
    />
  );
};

type Props = {
  value: DateRangeValue;
  onChange: (value: DateRangeValue) => void;
  since?: number;
};

export const ActivityDateRangeFilter = ({ value, onChange, since }: Props) => {
  const { t } = useTranslate();
  const id = useId();
  const formatDateRange = useDateRangeFormatter();
  const [anchorEl, setAnchorEl] = useState<HTMLElement | null>(null);
  const [showCalendar, setShowCalendar] = useState(false);
  const triggerRef = useRef<HTMLDivElement>(null);
  const [draft, setDraft] = useState<{ from?: number; to?: number }>({});
  const [months, setMonths] = useState(() => getCalendarMonths({}));

  const presets: { value: DateRangePreset; label: string }[] = [
    { value: 'ALL', label: t('activity_date_all_time') },
    { value: 'TODAY', label: t('activity_date_today') },
    { value: 'YESTERDAY', label: t('activity_date_yesterday') },
    {
      value: 'LAST_7_DAYS',
      label: t('activity_date_last_7_days'),
    },
    { value: 'THIS_MONTH', label: t('activity_date_this_month') },
    { value: 'LAST_MONTH', label: t('activity_date_last_month') },
    { value: 'CUSTOM', label: t('activity_date_custom') },
  ];

  const label =
    value.preset === 'CUSTOM' && value.from !== undefined
      ? formatDateRange(value.from, value.to ?? value.from)
      : presets.find((p) => p.value === value.preset)?.label;

  const open = () => {
    setAnchorEl(triggerRef.current);
    setShowCalendar(value.preset === 'CUSTOM');
    setDraft({ from: value.from, to: value.to });
    setMonths(getCalendarMonths(value));
  };

  const close = () => {
    setAnchorEl(null);
    setShowCalendar(false);
  };

  const pickDay = (day: Date | null) => {
    if (!day) return;
    const range = addDayToRange(draft, day);
    setDraft(range);
    if (range.to !== undefined) onChange({ preset: 'CUSTOM', ...range });
  };

  const sinceDate = since !== undefined ? startOfDay(since) : undefined;
  const setLeftMonth = (month: Date) =>
    setMonths((m) => ({ ...m, left: startOfMonth(month) }));
  const setRightMonth = (month: Date) =>
    setMonths((m) => ({ ...m, right: startOfMonth(month) }));
  const rangeProps = { rangeFrom: draft.from, rangeTo: draft.to ?? draft.from };
  const calendarProps: DateCalendarProps<Date> = {
    value: null,
    onChange: (day, state) => state === 'finish' && pickDay(day),
    views: ['year', 'month', 'day'],
    openTo: 'day',
    showDaysOutsideCurrentMonth: true,
    disableFuture: true,
    slots: { day: RangeDay },
    slotProps: { day: rangeProps as never },
  };

  return (
    <>
      <FormControl
        ref={triggerRef}
        variant="outlined"
        size="small"
        focused={anchorEl ? true : undefined}
        data-cy="activity-stream-filter-time"
      >
        <span id={`${id}-name`} hidden>
          {t('activity_filter_time')}
        </span>
        <StyledSelect
          value={value.preset}
          open={false}
          onOpen={open}
          IconComponent={Calendar}
          labelId={`${id}-name`}
          id={`${id}-value`}
          renderValue={() => (
            <StyledFilterValue color="textPrimary" variant="body1">
              {label}
            </StyledFilterValue>
          )}
        >
          <MenuItem value={value.preset}>{label}</MenuItem>
        </StyledSelect>
      </FormControl>
      <Popover
        open={Boolean(anchorEl)}
        anchorEl={anchorEl}
        onClose={close}
        anchorOrigin={{ vertical: 'bottom', horizontal: 'right' }}
        transformOrigin={{ vertical: 'top', horizontal: 'right' }}
      >
        <StyledPanel>
          <StyledPresets>
            {presets.map((preset) => (
              <MenuItem
                key={preset.value}
                selected={
                  preset.value === 'CUSTOM'
                    ? showCalendar
                    : !showCalendar && value.preset === preset.value
                }
                onClick={() => {
                  if (preset.value === 'CUSTOM') {
                    setShowCalendar(true);
                    return;
                  }
                  onChange({ preset: preset.value });
                  close();
                }}
                data-cy="activity-date-preset"
                data-cy-preset={preset.value}
              >
                {preset.label}
              </MenuItem>
            ))}
          </StyledPresets>
          {showCalendar && (
            <StyledCalendars data-cy="activity-date-calendars">
              <DateCalendar
                {...calendarProps}
                referenceDate={months.left}
                onMonthChange={setLeftMonth}
                onYearChange={setLeftMonth}
                minDate={sinceDate}
                maxDate={subDays(months.right, 1)}
              />
              <DateCalendar
                {...calendarProps}
                referenceDate={months.right}
                onMonthChange={setRightMonth}
                onYearChange={setRightMonth}
                minDate={addMonths(months.left, 1)}
              />
            </StyledCalendars>
          )}
        </StyledPanel>
      </Popover>
    </>
  );
};
