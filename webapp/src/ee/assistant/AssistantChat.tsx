import { useState } from 'react';
import { Alert, Box, Button, styled, Typography } from '@mui/material';
import { ClockRewind, Plus } from '@untitled-ui/icons-react';
import { useTranslate } from '@tolgee/react';

import { components } from 'tg.service/apiSchema.generated';
import { usePreferredOrganization, useUser } from 'tg.globalContext/helpers';

import { useAssistantChat } from 'tg.ee.module/assistant/useAssistantChat';
import { useAssistantErrorMessage } from 'tg.ee.module/assistant/useAssistantErrorMessage';
import { useFollowBottom } from 'tg.ee.module/assistant/useFollowBottom';
import { ChatInput } from 'tg.ee.module/assistant/components/ChatInput';
import { ModelPicker } from 'tg.ee.module/assistant/components/ModelPicker';
import { ProjectPicker } from 'tg.ee.module/assistant/components/ProjectPicker';
import { EmptyState } from 'tg.ee.module/assistant/components/EmptyState';
import { MessageList } from 'tg.ee.module/assistant/components/MessageList';
import { AllowanceBar } from 'tg.ee.module/assistant/components/AllowanceBar';

type AssistantInfoModel = components['schemas']['AssistantInfoModel'];

const StyledColumn = styled(Box)`
  width: 100%;
  max-width: 780px;
  margin: 0 auto;
`;

type Props = {
  organizationId: number;
  info: AssistantInfoModel;
  projectId?: number;
};

export const AssistantChat = ({
  organizationId,
  info,
  projectId: fixedProjectId,
}: Props) => {
  const { t } = useTranslate();
  const user = useUser();
  const { preferredOrganization } = usePreferredOrganization();
  const [selectedProjectId, setSelectedProjectId] = useState<number>();
  const [provider, setProvider] = useState<string | undefined>(
    info.providers[0]?.name
  );
  const chat = useAssistantChat({
    organizationId,
    projectId: fixedProjectId ?? selectedProjectId,
    provider,
  });
  const { state } = chat;
  const bottomRef = useFollowBottom(state.messages);

  const pendingApproval = state.messages.some((m) =>
    m.toolCalls.some((c) => c.status === 'PENDING_APPROVAL')
  );
  const capped =
    state.error === 'cap_reached' || state.error === 'out_of_credits';
  const disabled = state.running || pendingApproval || capped;
  const inConversation = state.messages.length > 0;
  const quickStart = preferredOrganization?.quickStart;
  const welcome = Boolean(
    fixedProjectId === undefined &&
      quickStart &&
      !quickStart.finished &&
      !quickStart.completedSteps.length
  );

  const open = async (conversationId: number) => {
    const conversation = await chat.load(conversationId);
    if (!conversation) {
      return;
    }
    if (fixedProjectId === undefined) {
      setSelectedProjectId(conversation.projectId);
    }
    if (info.providers.some((p) => p.name === conversation.provider)) {
      setProvider(conversation.provider);
    }
  };

  const errorMessage = useAssistantErrorMessage();

  const placeholder = () => {
    if (state.error === 'cap_reached') {
      return t(
        'assistant_input_placeholder_capped',
        'Allowance used up for this month'
      );
    }
    if (state.error === 'out_of_credits') {
      return t('assistant_input_placeholder_no_credits', 'No credits left');
    }
    if (inConversation) {
      return t(
        'assistant_input_placeholder_reply',
        'Reply or ask for something else'
      );
    }
    if (welcome) {
      return t(
        'assistant_input_placeholder_welcome',
        'For example: a React web app in English, and I need German and Czech'
      );
    }
    return t(
      'assistant_input_placeholder',
      'Ask about this project or tell me what to change'
    );
  };

  const input = (
    <ChatInput
      placeholder={placeholder()}
      disabled={disabled}
      onSend={chat.send}
    >
      {fixedProjectId === undefined && (
        <ProjectPicker
          organizationId={organizationId}
          value={selectedProjectId}
          onChange={setSelectedProjectId}
          disabled={disabled}
        />
      )}
      <ModelPicker
        providers={info.providers}
        value={provider}
        onChange={setProvider}
        disabled={disabled}
      />
    </ChatInput>
  );

  const errorAlert = state.error && (
    <Alert
      severity={capped ? 'warning' : 'error'}
      sx={{ borderRadius: '12px', alignItems: 'center', my: 3 }}
    >
      {errorMessage(state.error)}
    </Alert>
  );

  if (!inConversation) {
    return (
      <StyledColumn pb={{ xs: 10, sm: 3 }}>
        {errorAlert}
        <EmptyState
          welcome={welcome}
          firstName={user?.name?.trim().split(' ')[0]}
          organizationId={organizationId}
          input={input}
          onSend={chat.send}
          onOpen={open}
        />
        <AllowanceBar info={info} />
      </StyledColumn>
    );
  }

  return (
    <StyledColumn>
      <Box
        display="flex"
        alignItems="center"
        gap={1}
        py={1.25}
        mb={3}
        flexWrap="wrap"
        sx={{ borderBottom: '1px solid', borderColor: 'divider' }}
      >
        <Typography
          component="h1"
          fontSize={17}
          fontWeight={500}
          flexGrow={1}
          minWidth={0}
        >
          {state.title}
        </Typography>
        <Button
          size="small"
          color="inherit"
          startIcon={<ClockRewind width={18} height={18} />}
          onClick={chat.reset}
        >
          {t('assistant_history', 'History')}
        </Button>
        <Button
          size="small"
          variant="outlined"
          color="primary"
          startIcon={<Plus width={18} height={18} />}
          onClick={chat.reset}
          data-cy="assistant-new-chat"
        >
          {t('assistant_new_chat', 'New chat')}
        </Button>
      </Box>
      <MessageList
        messages={state.messages}
        running={state.running}
        liveToolCallIds={chat.liveToolCallIds}
        onDecide={chat.approve}
      />
      {errorAlert}
      <Box
        sx={{
          position: 'sticky',
          bottom: 0,
          pt: 1.5,
          pb: { xs: 10, sm: 3 },
          bgcolor: 'background.default',
          zIndex: 2,
        }}
      >
        {input}
        <AllowanceBar info={info} />
      </Box>
      <div ref={bottomRef} />
    </StyledColumn>
  );
};
