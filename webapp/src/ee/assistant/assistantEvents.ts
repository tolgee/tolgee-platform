import { components } from 'tg.service/apiSchema.generated';

export type AssistantMessage = components['schemas']['AssistantMessage'];
export type AssistantToolCall = components['schemas']['AssistantToolCall'];

export type AssistantEvent =
  | { type: 'conversation'; id: number; title: string }
  | { type: 'text_delta'; text: string }
  | { type: 'text'; text: string }
  | { type: 'tool_started'; toolCall: AssistantToolCall }
  | { type: 'tool_finished'; toolCall: AssistantToolCall }
  | { type: 'approval_required'; toolCall: AssistantToolCall }
  | { type: 'error'; code: string }
  | { type: 'done' };

export type ChatState = {
  conversationId?: number;
  title?: string;
  messages: AssistantMessage[];
  running: boolean;
  error?: string;
  /** The last message is still receiving text deltas of the current step. */
  streaming?: boolean;
};

function upsertToolCall(
  messages: AssistantMessage[],
  toolCall: AssistantToolCall
): AssistantMessage[] {
  const last = messages[messages.length - 1];
  if (last?.role !== 'ASSISTANT') {
    return [...messages, { role: 'ASSISTANT', toolCalls: [toolCall] }];
  }
  const exists = last.toolCalls.some((c) => c.id === toolCall.id);
  const toolCalls = exists
    ? last.toolCalls.map((c) => (c.id === toolCall.id ? toolCall : c))
    : [...last.toolCalls, toolCall];
  return [...messages.slice(0, -1), { ...last, toolCalls }];
}

export function applyAssistantEvent(
  state: ChatState,
  event: AssistantEvent
): ChatState {
  switch (event.type) {
    case 'conversation':
      return { ...state, conversationId: event.id, title: event.title };
    case 'text_delta': {
      if (!state.streaming) {
        return {
          ...state,
          streaming: true,
          messages: [
            ...state.messages,
            { role: 'ASSISTANT', text: event.text, toolCalls: [] },
          ],
        };
      }
      const last = state.messages[state.messages.length - 1];
      return {
        ...state,
        messages: [
          ...state.messages.slice(0, -1),
          { ...last, text: (last.text ?? '') + event.text },
        ],
      };
    }
    case 'text': {
      const message: AssistantMessage = {
        role: 'ASSISTANT',
        text: event.text || undefined,
        toolCalls: [],
      };
      const previous = state.streaming
        ? state.messages.slice(0, -1)
        : state.messages;
      return { ...state, streaming: false, messages: [...previous, message] };
    }
    case 'tool_started':
    case 'tool_finished':
    case 'approval_required':
      return {
        ...state,
        messages: upsertToolCall(state.messages, event.toolCall),
      };
    case 'error':
      return { ...state, error: event.code, running: false, streaming: false };
    case 'done':
      return { ...state, running: false, streaming: false };
  }
  return state;
}
