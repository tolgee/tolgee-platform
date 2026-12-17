import { MenuItem, Select } from '@mui/material';
import { useTranslate } from '@tolgee/react';

import { useApiQuery } from 'tg.service/http/useQueryApi';

type Props = {
  organizationId: number;
  value: number | undefined;
  onChange: (projectId: number | undefined) => void;
  disabled?: boolean;
};

export const ProjectPicker = ({
  organizationId,
  value,
  onChange,
  disabled,
}: Props) => {
  const { t } = useTranslate();
  // shortcut: lists the first 100 projects only, add search when organizations outgrow it
  const projects = useApiQuery({
    url: '/v2/organizations/{id}/projects',
    method: 'get',
    path: { id: organizationId },
    query: { size: 100 },
  });
  const items = projects.data?._embedded?.projects ?? [];

  return (
    <Select
      size="small"
      variant="standard"
      disableUnderline
      disabled={disabled}
      value={items.some((p) => p.id === value) ? value : ''}
      displayEmpty
      onChange={(e) =>
        onChange(e.target.value === '' ? undefined : Number(e.target.value))
      }
      inputProps={{ 'aria-label': t('assistant_project_label', 'Project') }}
      sx={{
        fontSize: 14,
        color: 'text.secondary',
        '& .MuiSelect-select': { py: 0.5 },
      }}
    >
      <MenuItem value="" sx={{ fontSize: 14 }}>
        {t('assistant_no_project', 'No project')}
      </MenuItem>
      {items.map((p) => (
        <MenuItem key={p.id} value={p.id} sx={{ fontSize: 14 }}>
          {p.name}
        </MenuItem>
      ))}
    </Select>
  );
};
