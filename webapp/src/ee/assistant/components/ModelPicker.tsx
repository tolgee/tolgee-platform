import { MenuItem, Select } from '@mui/material';
import { useTranslate } from '@tolgee/react';

import { components } from 'tg.service/apiSchema.generated';

type AssistantProviderModel = components['schemas']['AssistantProviderModel'];

type Props = {
  providers: AssistantProviderModel[];
  value: string | undefined;
  onChange: (provider: string) => void;
  disabled?: boolean;
};

export const ModelPicker = ({
  providers,
  value,
  onChange,
  disabled,
}: Props) => {
  const { t } = useTranslate();

  if (providers.length <= 1) {
    return null;
  }

  return (
    <Select
      size="small"
      variant="standard"
      disableUnderline
      disabled={disabled}
      value={value ?? ''}
      onChange={(e) => onChange(e.target.value)}
      inputProps={{ 'aria-label': t('assistant_model_label', 'Model') }}
      renderValue={(v) => v}
      sx={{
        fontSize: 14,
        color: 'text.secondary',
        '& .MuiSelect-select': { py: 0.5 },
      }}
    >
      {providers.map((p) => (
        <MenuItem key={p.name} value={p.name} sx={{ fontSize: 14 }}>
          {p.name}
        </MenuItem>
      ))}
    </Select>
  );
};
