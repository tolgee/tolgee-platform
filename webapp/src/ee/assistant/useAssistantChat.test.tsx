import { act } from 'react';
import { createRoot } from 'react-dom/client';

import { ApiError } from 'tg.service/http/ApiError';
import { useAssistantChat } from 'tg.ee.module/assistant/useAssistantChat';

let streamedEvents: unknown[] = [];
let streamRejection: unknown;
let loadFails = false;

vi.mock('react-query', () => ({ useQueryClient: () => ({}) }));

vi.mock('tg.service/http/useQueryApi', () => ({
  invalidateUrlPrefix: () => undefined,
}));

vi.mock('tg.service/http/readNdJson', () => ({
  readNdJson: async (_: unknown, onItem: (item: unknown) => void) =>
    streamedEvents.forEach(onItem),
}));

vi.mock('tg.service/http/ApiSchemaHttpService', () => ({
  apiSchemaHttpService: {
    schemaRequestRaw: () => async () => {
      if (streamRejection) {
        throw streamRejection;
      }
      return { body: { getReader: () => ({}) } };
    },
    schemaRequest: () => async () => {
      if (loadFails) {
        throw new Error('network');
      }
      return { id: 7, title: 'Replace', messages: [] };
    },
  },
}));

const toolCall = {
  id: 'fr-1',
  name: 'find_and_replace',
  title: 'Find and replace',
  arguments: {},
  status: 'DONE',
};

let chat: ReturnType<typeof useAssistantChat>;

const Harness = () => {
  chat = useAssistantChat({ organizationId: 1 });
  return null;
};

describe('useAssistantChat live tool calls', () => {
  beforeAll(() => {
    (globalThis as any).IS_REACT_ACT_ENVIRONMENT = true;
  });

  beforeEach(async () => {
    streamRejection = undefined;
    loadFails = false;
    streamedEvents = [
      { type: 'conversation', id: 7, title: 'Replace' },
      { type: 'tool_finished', toolCall },
      { type: 'done' },
    ];
    await act(async () => {
      createRoot(document.createElement('div')).render(<Harness />);
    });
    await act(async () => {
      await chat.send('Replace dog with cat in English');
    });
  });

  it('marks a call that finished in this session as live', () => {
    expect(chat.liveToolCallIds.has('fr-1')).toBe(true);
  });

  it('restores a reopened conversation with no live calls', async () => {
    await act(async () => {
      await chat.load(7);
    });
    expect(chat.liveToolCallIds.size).toBe(0);
  });

  it('keeps live calls when a failed approval reloads the conversation', async () => {
    streamedEvents = [{ type: 'error', code: 'time_limit' }];
    await act(async () => {
      await chat.approve('mt-1', true);
    });
    expect(chat.liveToolCallIds.has('fr-1')).toBe(true);
    expect(chat.state.error).toBe('time_limit');
  });

  it('keeps the conversation when the reload after a failed approval fails', async () => {
    streamedEvents = [{ type: 'error', code: 'time_limit' }];
    loadFails = true;
    await act(async () => {
      await chat.approve('mt-1', true);
    });
    expect(chat.state.conversationId).toBe(7);
    expect(chat.state.messages.length).toBeGreaterThan(0);
    expect(chat.state.error).toBe('internal_error');
  });

  it('shows the error code of a request the server rejected before streaming', async () => {
    streamRejection = new ApiError('Api error', { code: 'conversation_busy' });
    await act(async () => {
      await chat.send('Again');
    });
    expect(chat.state.error).toBe('conversation_busy');
  });
});
