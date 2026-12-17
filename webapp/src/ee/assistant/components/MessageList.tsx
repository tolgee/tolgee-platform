import { Box, CircularProgress } from '@mui/material';

import { AssistantMessage as AssistantMessageModel } from 'tg.ee.module/assistant/assistantEvents';
import { projectCardsByMessage } from 'tg.ee.module/assistant/projectCards';

import { UserMessage } from 'tg.ee.module/assistant/components/UserMessage';
import { AssistantMark } from 'tg.ee.module/assistant/components/AssistantMark';
import { AssistantMessage } from 'tg.ee.module/assistant/components/AssistantMessage';
import { MarkdownMessage } from 'tg.ee.module/assistant/components/MarkdownMessage';
import { ApprovalCard } from 'tg.ee.module/assistant/components/ApprovalCard';
import { ProjectCard } from 'tg.ee.module/assistant/components/ProjectCard';
import { ToolCallView } from 'tg.ee.module/assistant/components/ToolCallView';

type Props = {
  messages: AssistantMessageModel[];
  running: boolean;
  liveToolCallIds: Set<string>;
  onDecide: (toolCallId: string, approved: boolean) => void;
};

export const MessageList = ({
  messages,
  running,
  liveToolCallIds,
  onDecide,
}: Props) => {
  const projectCards = projectCardsByMessage(messages);
  const visible = (m: AssistantMessageModel) =>
    m.role === 'USER' || Boolean(m.text || m.toolCalls.length);
  let previousRole: AssistantMessageModel['role'] | undefined;
  const firstOfTurn = messages.map((message) => {
    const first = previousRole !== 'ASSISTANT';
    if (visible(message)) {
      previousRole = message.role;
    }
    return first;
  });
  const runningFirstOfTurn = previousRole !== 'ASSISTANT';
  return (
    <>
      {messages.map((message, index) =>
        message.role === 'USER' ? (
          <UserMessage key={index} text={message.text ?? ''} />
        ) : !visible(message) ? null : (
          <AssistantMessage key={index} mark={firstOfTurn[index]}>
            {message.text && <MarkdownMessage text={message.text} />}
            {message.toolCalls.map((toolCall) =>
              toolCall.status === 'PENDING_APPROVAL' ? (
                <ApprovalCard
                  key={toolCall.id}
                  toolCall={toolCall}
                  disabled={running}
                  onDecide={onDecide}
                />
              ) : (
                <ToolCallView
                  key={toolCall.id}
                  toolCall={toolCall}
                  live={liveToolCallIds.has(toolCall.id)}
                />
              )
            )}
            {projectCards[index].map((projectId) => (
              <ProjectCard key={projectId} projectId={projectId} />
            ))}
          </AssistantMessage>
        )
      )}
      {running && (
        <Box display="flex" gap={1.5} mb={3} alignItems="center">
          <Box width={28} flexShrink={0}>
            {runningFirstOfTurn && <AssistantMark />}
          </Box>
          <CircularProgress size={20} />
        </Box>
      )}
    </>
  );
};
