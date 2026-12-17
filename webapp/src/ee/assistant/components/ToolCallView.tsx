import { AssistantToolCall } from 'tg.ee.module/assistant/assistantEvents';
import {
  FIND_AND_REPLACE_TOOL,
  SHOW_TRANSLATIONS_TOOL,
} from 'tg.ee.module/assistant/projectCards';
import { parseFindReplaceArguments } from 'tg.ee.module/assistant/findReplace';
import { parseShowTranslationsArguments } from 'tg.ee.module/assistant/translationsLink';

import { ToolCallCard } from 'tg.ee.module/assistant/components/ToolCallCard';
import { EmbeddedTranslations } from 'tg.ee.module/assistant/components/EmbeddedTranslations';
import { FindReplace } from 'tg.ee.module/assistant/components/FindReplace';

type Props = {
  toolCall: AssistantToolCall;
  live: boolean;
};

export const ToolCallView = ({ toolCall, live }: Props) => {
  const done = toolCall.status === 'DONE';
  const translationsArgs =
    done && toolCall.name === SHOW_TRANSLATIONS_TOOL
      ? parseShowTranslationsArguments(toolCall.arguments)
      : undefined;
  const findReplaceArgs =
    done && toolCall.name === FIND_AND_REPLACE_TOOL
      ? parseFindReplaceArguments(toolCall.arguments)
      : undefined;
  return (
    <>
      <ToolCallCard toolCall={toolCall} />
      {translationsArgs && <EmbeddedTranslations args={translationsArgs} />}
      {findReplaceArgs && <FindReplace args={findReplaceArgs} live={live} />}
    </>
  );
};
