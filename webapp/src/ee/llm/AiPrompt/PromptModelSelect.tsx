import {
  Box,
  ListItemText,
  MenuItem,
  Select,
  Tooltip,
  Typography,
} from '@mui/material';
import { useTranslate } from '@tolgee/react';
import { InfoCircle } from '@untitled-ui/icons-react';

import { components } from 'tg.service/apiSchema.generated';
import { getProviderHosting } from 'tg.ee.module/llm/getProviderHosting';

type ProvidersModel =
  components['schemas']['CollectionModelLlmProviderSimpleModel'];

type ProviderModel = components['schemas']['LlmProviderSimpleModel'];

type Props = {
  provider: string;
  onProviderChange: (provider: string) => void;
  providers: ProvidersModel | undefined;
};

export const PromptModelSelect = ({
  provider,
  onProviderChange,
  providers,
}: Props) => {
  const { t } = useTranslate();

  const getName = (model: ProviderModel) =>
    model.resolvesToName
      ? t('ai_prompt_provider_server_default', { name: model.resolvesToName })
      : model.name;

  const items = providers?._embedded?.providers;
  const selected = items?.find((i) => i.name === provider);
  const selectedHosting = selected && getProviderHosting(selected);

  return (
    <Box display="grid" gap={0.5}>
      <Box display="flex" alignItems="center" gap={0.5}>
        <Typography variant="caption" color="textSecondary">
          {t('ai_prompt_model_label')}
        </Typography>
        <Tooltip title={t('ai_prompt_model_tooltip')} disableInteractive>
          <Box display="flex">
            <InfoCircle width={16} height={16} />
          </Box>
        </Tooltip>
      </Box>
      <Select
        size="small"
        value={provider}
        onChange={(e) => onProviderChange(e.target.value)}
        sx={{ width: '50%' }}
        renderValue={() => selected && getName(selected)}
        data-cy="ai-prompt-provider-select"
      >
        {items?.map((i) => (
          <MenuItem
            key={i.name}
            value={i.name}
            data-cy="ai-prompt-provider-item"
          >
            <ListItemText
              primary={getName(i)}
              secondary={
                getProviderHosting(i) && (
                  <span data-cy="ai-prompt-provider-hosting">
                    {getProviderHosting(i)}
                  </span>
                )
              }
              sx={{ my: 0 }}
            />
          </MenuItem>
        ))}
      </Select>
      {selectedHosting && (
        <Typography
          variant="caption"
          color="textSecondary"
          data-cy="ai-prompt-provider-selected-hosting"
        >
          {selectedHosting}
        </Typography>
      )}
    </Box>
  );
};
