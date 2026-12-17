import { useEffect, useRef, useState } from 'react';
import { useQueryClient } from 'react-query';

import { components, paths } from 'tg.service/apiSchema.generated';
import { ApiError } from 'tg.service/http/ApiError';
import { apiSchemaHttpService } from 'tg.service/http/ApiSchemaHttpService';
import { invalidateUrlPrefix } from 'tg.service/http/useQueryApi';

import {
  applyAssistantEvent,
  AssistantEvent,
  ChatState,
} from 'tg.ee.module/assistant/assistantEvents';
import { readNdJson } from 'tg.service/http/readNdJson';

type AssistantMessageRequest = components['schemas']['AssistantMessageRequest'];
type AssistantConversationModel =
  components['schemas']['AssistantConversationModel'];

const MESSAGES_URL =
  '/v2/organizations/{organizationId}/assistant/messages' as const;

type Props = {
  organizationId: number;
  projectId?: number;
  provider?: string;
};

const INITIAL_STATE: ChatState = { messages: [], running: false };

type TurnOutcome =
  | { status: 'done' }
  | { status: 'aborted' }
  | { status: 'error'; code: string };

export const useAssistantChat = ({
  organizationId,
  projectId,
  provider,
}: Props) => {
  const [state, setState] = useState<ChatState>(INITIAL_STATE);
  const [liveToolCallIds, setLiveToolCallIds] = useState<Set<string>>(
    () => new Set()
  );
  const queryClient = useQueryClient();
  const abortRef = useRef<AbortController>();

  useEffect(() => () => abortRef.current?.abort(), []);

  const runTurn = async (
    body: AssistantMessageRequest,
    optimistic: (state: ChatState) => ChatState
  ): Promise<TurnOutcome> => {
    abortRef.current?.abort();
    const controller = new AbortController();
    abortRef.current = controller;
    setState((s) => ({
      ...optimistic(s),
      running: true,
      streaming: false,
      error: undefined,
    }));

    let finished = false;
    let changedData = false;
    let errorCode: string | undefined;
    const onEvent = (event: AssistantEvent) => {
      if (controller.signal.aborted) {
        return;
      }
      finished ||= event.type === 'done' || event.type === 'error';
      if (event.type === 'error') {
        errorCode = event.code;
      }
      setState((s) => applyAssistantEvent(s, event));
      if (event.type === 'tool_finished') {
        setLiveToolCallIds((ids) => new Set(ids).add(event.toolCall.id));
      }
      changedData ||=
        event.type === 'tool_finished' && event.toolCall.status === 'DONE';
    };

    const stream = async () => {
      const response = await apiSchemaHttpService.schemaRequestRaw<
        typeof MESSAGES_URL,
        'post',
        paths
      >(MESSAGES_URL, 'post', {
        signal: controller.signal,
        disableAutoErrorHandle: true,
      })({
        path: { organizationId },
        content: { 'application/json': body },
      });
      const reader = response.body?.getReader();
      if (reader) {
        await readNdJson(reader, onEvent);
      }
    };
    await stream().catch((e) => {
      if (e instanceof ApiError && e.code) {
        errorCode = e.code;
      }
    });

    if (changedData) {
      invalidateUrlPrefix(queryClient, ['/v2/projects', '/v2/organizations']);
    }
    if (controller.signal.aborted) {
      return { status: 'aborted' };
    }
    if (!finished) {
      errorCode ??= 'internal_error';
      setState((s) => ({ ...s, running: false, error: errorCode }));
    }
    invalidateUrlPrefix(
      queryClient,
      '/v2/organizations/{organizationId}/assistant'
    );
    return errorCode
      ? { status: 'error', code: errorCode }
      : { status: 'done' };
  };

  const send = (message: string) =>
    runTurn(
      {
        conversationId: state.conversationId,
        projectId,
        provider,
        message,
      },
      (s) => ({
        ...s,
        messages: [
          ...s.messages,
          { role: 'USER', text: message, toolCalls: [] },
        ],
      })
    );

  const approve = async (toolCallId: string, approved: boolean) => {
    const conversationId = state.conversationId;
    const outcome = await runTurn(
      {
        conversationId,
        approval: { toolCallId, approved },
      },
      // the server emits no event for a declined call
      (s) => ({
        ...s,
        messages: s.messages.map((m) => ({
          ...m,
          toolCalls: m.toolCalls.map((c) =>
            c.id === toolCallId
              ? { ...c, status: approved ? 'RUNNING' : 'DECLINED' }
              : c
          ),
        })),
      })
    );
    if (outcome.status === 'error' && conversationId !== undefined) {
      await resyncAfterFailedApproval(conversationId, outcome.code);
    }
  };

  /** The optimistic RUNNING or DECLINED status may not match the server after an error. */
  const resyncAfterFailedApproval = async (
    conversationId: number,
    code: string
  ) => {
    if (await load(conversationId, { resync: true })) {
      setState((s) => ({ ...s, error: code }));
    }
  };

  const reset = () => {
    abortRef.current?.abort();
    setState(INITIAL_STATE);
    setLiveToolCallIds(new Set());
  };

  /**
   * `resync` reloads the conversation already shown: it keeps the messages and the calls that are live in this
   * session until the server answers, and keeps them on failure.
   */
  const load = async (
    conversationId: number,
    { resync = false }: { resync?: boolean } = {}
  ): Promise<AssistantConversationModel | undefined> => {
    if (resync) {
      abortRef.current?.abort();
    } else {
      reset();
    }
    const controller = new AbortController();
    abortRef.current = controller;
    const conversation = await apiSchemaHttpService
      .schemaRequest(
        '/v2/organizations/{organizationId}/assistant/conversations/{conversationId}',
        'get',
        { signal: controller.signal, disableAutoErrorHandle: true }
      )({ path: { organizationId, conversationId } })
      .catch(() => undefined);
    if (controller.signal.aborted) {
      return undefined;
    }
    if (!conversation) {
      setState((s) => ({ ...s, running: false, error: 'internal_error' }));
      return undefined;
    }
    setState({
      conversationId: conversation.id,
      title: conversation.title,
      messages: conversation.messages,
      running: false,
    });
    return conversation;
  };

  return { state, liveToolCallIds, send, approve, load, reset };
};
