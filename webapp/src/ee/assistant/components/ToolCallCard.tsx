import { Box, CircularProgress, Tooltip, Typography } from '@mui/material';
import {
  AlertCircle,
  CheckCircle,
  SlashCircle01,
} from '@untitled-ui/icons-react';
import { useTranslate } from '@tolgee/react';

import { AssistantToolCall } from 'tg.ee.module/assistant/assistantEvents';
import { AssistantCard } from 'tg.ee.module/assistant/components/AssistantCard';

export const ToolCallCard = ({ toolCall }: { toolCall: AssistantToolCall }) => {
  const { t } = useTranslate();

  const status = {
    QUEUED: {
      label: t('assistant_tool_status_queued', 'Waiting'),
      icon: <CircularProgress size={18} />,
    },
    RUNNING: {
      label: t('assistant_tool_status_running', 'Running'),
      icon: <CircularProgress size={18} />,
    },
    PENDING_APPROVAL: {
      label: t('assistant_tool_status_pending', 'Waiting for approval'),
      icon: <CircularProgress size={18} />,
    },
    DONE: {
      label: t('assistant_tool_status_done', 'Done'),
      icon: (
        <Box color="success.main" display="flex">
          <CheckCircle width={20} height={20} />
        </Box>
      ),
    },
    ERROR: {
      label: t('assistant_tool_status_error', 'Failed'),
      icon: (
        <Box color="error.main" display="flex">
          <AlertCircle width={20} height={20} />
        </Box>
      ),
    },
    DECLINED: {
      label: t('assistant_tool_status_declined', 'Declined'),
      icon: (
        <Box color="text.secondary" display="flex">
          <SlashCircle01 width={20} height={20} />
        </Box>
      ),
    },
  }[toolCall.status];

  return (
    <AssistantCard
      data-cy="assistant-tool-call"
      sx={{
        px: 1.5,
        py: 1,
        display: 'flex',
        alignItems: 'center',
        gap: 1.25,
        flexWrap: 'wrap',
      }}
    >
      <Tooltip title={status.label}>
        <Box display="flex" aria-label={status.label}>
          {status.icon}
        </Box>
      </Tooltip>
      <Box flexGrow={1} minWidth={0}>
        <Typography fontSize={15}>{toolCall.title}</Typography>
        {toolCall.status === 'ERROR' && toolCall.result && (
          <Typography fontSize={13} color="text.secondary">
            {toolCall.result}
          </Typography>
        )}
        {toolCall.status === 'DECLINED' && (
          <Typography fontSize={13} color="text.secondary">
            {status.label}
          </Typography>
        )}
      </Box>
    </AssistantCard>
  );
};
