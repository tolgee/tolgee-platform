import {
  applyAssistantEvent,
  AssistantEvent,
  ChatState,
} from 'tg.ee.module/assistant/assistantEvents';

const toolCall = (id: string, status: string) =>
  ({
    id,
    name: 'tool',
    title: `Tool ${id}`,
    arguments: {},
    status,
  } as any);

const run = (events: AssistantEvent[]) =>
  events.reduce<ChatState>(applyAssistantEvent, {
    messages: [{ role: 'USER', text: 'Hi', toolCalls: [] }],
    running: true,
  });

describe('applyAssistantEvent', () => {
  it('builds one assistant message with upserted tool calls', () => {
    const state = run([
      { type: 'conversation', id: 7, title: 'Hi' },
      { type: 'text', text: 'Working on it' },
      { type: 'tool_started', toolCall: toolCall('a', 'RUNNING') },
      { type: 'tool_finished', toolCall: toolCall('a', 'DONE') },
      {
        type: 'approval_required',
        toolCall: toolCall('b', 'PENDING_APPROVAL'),
      },
      { type: 'done' },
    ]);

    expect(state.conversationId).toBe(7);
    expect(state.title).toBe('Hi');
    expect(state.running).toBe(false);
    expect(state.messages).toHaveLength(2);
    const assistant = state.messages[1];
    expect(assistant.role).toBe('ASSISTANT');
    expect(assistant.text).toBe('Working on it');
    expect(assistant.toolCalls.map((c) => [c.id, c.status])).toEqual([
      ['a', 'DONE'],
      ['b', 'PENDING_APPROVAL'],
    ]);
  });

  it('adds an assistant message for a tool call without preceding text', () => {
    const state = run([
      { type: 'tool_started', toolCall: toolCall('a', 'RUNNING') },
    ]);
    expect(state.messages[1].role).toBe('ASSISTANT');
    expect(state.messages[1].toolCalls[0].status).toBe('RUNNING');
  });

  it('starts a new assistant message for each step, also without text', () => {
    const state = run([
      { type: 'text', text: 'First' },
      { type: 'tool_started', toolCall: toolCall('a', 'RUNNING') },
      { type: 'text', text: '' },
      { type: 'tool_started', toolCall: toolCall('b', 'RUNNING') },
    ]);
    expect(
      state.messages.slice(1).map((m) => [m.text, m.toolCalls.map((c) => c.id)])
    ).toEqual([
      ['First', ['a']],
      [undefined, ['b']],
    ]);
  });

  it('grows one message from text deltas and replaces it with the final text', () => {
    const state = run([
      { type: 'text_delta', text: 'Work' },
      { type: 'text_delta', text: 'ing' },
    ]);
    expect(state.messages.slice(1).map((m) => m.text)).toEqual(['Working']);

    const final = [
      { type: 'text', text: 'Working on it' },
      { type: 'tool_started', toolCall: toolCall('a', 'RUNNING') },
      {
        type: 'approval_required',
        toolCall: toolCall('b', 'PENDING_APPROVAL'),
      },
    ].reduce<ChatState>(
      (s, e) => applyAssistantEvent(s, e as AssistantEvent),
      state
    );
    expect(
      final.messages.slice(1).map((m) => [m.text, m.toolCalls.map((c) => c.id)])
    ).toEqual([['Working on it', ['a', 'b']]]);
  });

  it('starts a new streamed message for the next step', () => {
    const state = run([
      { type: 'text_delta', text: 'First' },
      { type: 'text', text: 'First' },
      { type: 'tool_started', toolCall: toolCall('a', 'RUNNING') },
      { type: 'text_delta', text: 'Sec' },
      { type: 'text_delta', text: 'ond' },
      { type: 'text', text: 'Second' },
    ]);
    expect(
      state.messages.slice(1).map((m) => [m.text, m.toolCalls.map((c) => c.id)])
    ).toEqual([
      ['First', ['a']],
      ['Second', []],
    ]);
  });

  it('stops running on error', () => {
    const state = run([{ type: 'error', code: 'cap_reached' }]);
    expect(state.error).toBe('cap_reached');
    expect(state.running).toBe(false);
  });
});
