import { Box, Button, Typography } from '@mui/material';
import { AlertTriangle } from '@untitled-ui/icons-react';
import { useTranslate } from '@tolgee/react';

import { AssistantToolCall } from 'tg.ee.module/assistant/assistantEvents';

import { AssistantCard } from 'tg.ee.module/assistant/components/AssistantCard';
import { CodeBlock } from 'tg.ee.module/assistant/components/CodeBlock';
import { MachineTranslateApproval } from 'tg.ee.module/assistant/components/MachineTranslateApproval';

type Props = {
  toolCall: AssistantToolCall;
  disabled?: boolean;
  onDecide: (toolCallId: string, approved: boolean) => void;
};

export const ApprovalCard = ({ toolCall, disabled, onDecide }: Props) => {
  const { t } = useTranslate();
  const keyNames = toolCall.arguments.keyNames;
  const isMachineTranslate =
    toolCall.name === 'machine_translate' && Array.isArray(keyNames);

  const raw = (
    <>
      <Typography fontSize={14} color="text.secondary" mt={0.5}>
        {t('assistant_approval_description', 'Nothing runs until you approve.')}
      </Typography>
      <CodeBlock
        language="JSON"
        code={JSON.stringify(toolCall.arguments, null, 2)}
        maxHeight={320}
      />
    </>
  );

  return (
    <AssistantCard sx={{ p: 2, borderColor: 'warning.main' }}>
      <Box display="flex" gap={1.25} alignItems="flex-start">
        <Box color="warning.main" display="flex" pt={0.25}>
          <AlertTriangle width={20} height={20} />
        </Box>
        <Box flexGrow={1}>
          <Typography fontSize={15} fontWeight={500}>
            {isMachineTranslate
              ? t(
                  'assistant_approval_mt_title',
                  'Machine translate {count, plural, one {# key} other {# keys}}',
                  { count: keyNames.length }
                )
              : toolCall.title}
          </Typography>
          {isMachineTranslate ? (
            <MachineTranslateApproval toolCall={toolCall} fallback={raw} />
          ) : (
            raw
          )}
          <Box display="flex" gap={1} mt={1.5} flexWrap="wrap">
            <Button
              variant="contained"
              color="primary"
              disabled={disabled}
              onClick={() => onDecide(toolCall.id, true)}
              data-cy="assistant-approve"
            >
              {t('assistant_approve', 'Approve')}
            </Button>
            <Button
              color="inherit"
              disabled={disabled}
              onClick={() => onDecide(toolCall.id, false)}
              data-cy="assistant-decline"
            >
              {t('assistant_decline', 'Decline')}
            </Button>
          </Box>
        </Box>
      </Box>
    </AssistantCard>
  );
};
