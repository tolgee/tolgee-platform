import { Box, LinearProgress, Tooltip, Typography } from '@mui/material';
import { useTranslate } from '@tolgee/react';

import { components } from 'tg.service/apiSchema.generated';

type AssistantInfoModel = components['schemas']['AssistantInfoModel'];

export const AllowanceBar = ({ info }: { info: AssistantInfoModel }) => {
  const { t } = useTranslate();

  if (info.creditLimit === undefined || info.creditLimit === null) {
    return null;
  }
  const percent = info.creditLimit
    ? Math.min(100, Math.round((info.usedCredits * 100) / info.creditLimit))
    : 100;
  if (percent < 80) {
    return null;
  }

  return (
    <Tooltip
      title={t(
        'assistant_allowance_tooltip',
        'The monthly limit for the AI assistant'
      )}
    >
      <Box
        display="flex"
        alignItems="center"
        gap={1}
        justifyContent="flex-end"
        mt={1}
      >
        <Typography fontSize={12} color="text.secondary">
          {t(
            'assistant_allowance_used',
            '{percent}% of your monthly allowance used',
            { percent }
          )}
        </Typography>
        <LinearProgress
          variant="determinate"
          value={percent}
          color={percent >= 100 ? 'error' : 'primary'}
          sx={{ width: 90, height: 6, borderRadius: 3 }}
        />
      </Box>
    </Tooltip>
  );
};
