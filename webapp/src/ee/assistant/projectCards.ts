import {
  AssistantMessage,
  AssistantToolCall,
} from 'tg.ee.module/assistant/assistantEvents';

export const SHOW_TRANSLATIONS_TOOL = 'show_translations';
export const FIND_AND_REPLACE_TOOL = 'find_and_replace';
const SHOW_PROJECTS_TOOL = 'show_projects';
const EMBEDDED_TOOLS = [SHOW_TRANSLATIONS_TOOL, FIND_AND_REPLACE_TOOL];

const asId = (value: unknown) =>
  typeof value === 'number' && Number.isInteger(value) ? value : undefined;

export function projectIdOfToolCall(
  toolCall: AssistantToolCall
): number | undefined {
  const fromArguments = asId(toolCall.arguments?.projectId);
  if (fromArguments !== undefined || toolCall.name !== 'create_project') {
    return fromArguments;
  }
  try {
    return asId(JSON.parse(toolCall.result ?? '')?.id);
  } catch {
    return undefined;
  }
}

/** For each message, the projects whose card it shows: each project once per turn, at the last step touching it. */
export function projectCardsByMessage(
  messages: AssistantMessage[]
): number[][] {
  const shownLaterInTurn = new Set<number>();
  return messages
    .slice()
    .reverse()
    .map((message) => {
      if (message.role === 'USER') {
        shownLaterInTurn.clear();
        return [];
      }
      const ids = message.toolCalls
        .filter((c) => c.status === 'DONE' && !EMBEDDED_TOOLS.includes(c.name))
        .flatMap((c) =>
          c.name === SHOW_PROJECTS_TOOL &&
          Array.isArray(c.arguments?.projectIds)
            ? c.arguments.projectIds.map(asId)
            : [projectIdOfToolCall(c)]
        )
        .filter((id): id is number => id !== undefined)
        .filter((id) => !shownLaterInTurn.has(id));
      const distinct = [...new Set(ids)];
      distinct.forEach((id) => shownLaterInTurn.add(id));
      return distinct;
    })
    .reverse();
}
