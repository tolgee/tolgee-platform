import {
  AssistantMessage,
  AssistantToolCall,
} from 'tg.ee.module/assistant/assistantEvents';
import {
  projectCardsByMessage,
  projectIdOfToolCall,
} from 'tg.ee.module/assistant/projectCards';

const call = (
  name: string,
  args: Record<string, unknown>,
  result?: string,
  status = 'DONE'
) =>
  ({
    id: name + JSON.stringify(args),
    name,
    title: name,
    arguments: args,
    status,
    result,
  } as AssistantToolCall);

const assistant = (...toolCalls: AssistantToolCall[]): AssistantMessage => ({
  role: 'ASSISTANT',
  toolCalls,
});
const user: AssistantMessage = { role: 'USER', text: 'Hi', toolCalls: [] };

describe('projectIdOfToolCall', () => {
  it('reads the projectId argument', () => {
    expect(projectIdOfToolCall(call('create_keys', { projectId: 5 }))).toBe(5);
  });

  it('reads the id from the create_project result', () => {
    expect(
      projectIdOfToolCall(
        call('create_project', { name: 'App' }, '{"id":12,"name":"App"}')
      )
    ).toBe(12);
  });

  it('returns undefined for a garbage create_project result', () => {
    expect(
      projectIdOfToolCall(call('create_project', {}, 'not json'))
    ).toBeUndefined();
    expect(
      projectIdOfToolCall(call('create_project', {}, '{"id":"x"}'))
    ).toBeUndefined();
    expect(projectIdOfToolCall(call('list_projects', {}))).toBeUndefined();
  });
});

describe('projectCardsByMessage', () => {
  it('shows a project only at the last step of a turn that touched it', () => {
    const messages = [
      user,
      assistant(call('get_key', { projectId: 1 }), call('x', { projectId: 2 })),
      assistant(call('set_translation', { projectId: 1 })),
      user,
      assistant(call('get_key', { projectId: 1 })),
    ];
    expect(projectCardsByMessage(messages)).toEqual([[], [2], [1], [], [1]]);
  });

  it('shows every project named by show_projects', () => {
    const messages = [
      user,
      assistant(call('show_projects', { projectIds: [3, 'x', 7, 3] })),
    ];
    expect(projectCardsByMessage(messages)).toEqual([[], [3, 7]]);
  });

  it('ignores calls that are not done, show_translations and find_and_replace', () => {
    const messages = [
      assistant(
        call('get_key', { projectId: 1 }, undefined, 'ERROR'),
        call('show_translations', { projectId: 2 }),
        call('find_and_replace', { projectId: 3 })
      ),
    ];
    expect(projectCardsByMessage(messages)).toEqual([[]]);
  });
});
