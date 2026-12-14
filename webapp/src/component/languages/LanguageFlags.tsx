import { Box, Tooltip } from '@mui/material';
import { FlagImage } from '@tginternal/library/components/languages/FlagImage';
import { components } from 'tg.service/apiSchema.generated';

type Language = components['schemas']['NotificationLanguageModel'];

const MAX_FLAGS = 4;

const label = (language: Language) => `${language.name} (${language.tag})`;

export const LanguageFlags = ({ languages }: { languages: Language[] }) => {
  const shown = languages.slice(0, MAX_FLAGS);
  const hidden = languages.slice(MAX_FLAGS);
  return (
    <Box display="flex" alignItems="center" gap={0.75}>
      {shown.map((l) => (
        <Tooltip key={l.id} title={label(l)} disableInteractive>
          <Box
            display="flex"
            data-cy="notifications-project-language"
            data-cy-tag={l.tag}
          >
            <FlagImage flagEmoji={l.flagEmoji ?? ''} height={16} />
          </Box>
        </Tooltip>
      ))}
      {hidden.length > 0 && (
        <Tooltip title={hidden.map(label).join(', ')} disableInteractive>
          <span>+{hidden.length}</span>
        </Tooltip>
      )}
    </Box>
  );
};
