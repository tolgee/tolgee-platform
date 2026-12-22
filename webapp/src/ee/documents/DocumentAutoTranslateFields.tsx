import { Box, Checkbox, FormControlLabel, Typography } from '@mui/material';
import { T, useTranslate } from '@tolgee/react';

import { useProjectLanguages } from 'tg.hooks/useProjectLanguages';
import { SwitchWithDescription } from 'tg.views/projects/project/components/SwitchWithDescription';

export type AutoTranslateValue = { enabled: boolean; languageIds: number[] };

type Props = {
  value: AutoTranslateValue;
  onChange: (value: AutoTranslateValue) => void;
  disabled?: boolean;
};

export const DocumentAutoTranslateFields = ({
  value,
  onChange,
  disabled,
}: Props) => {
  const { t } = useTranslate();
  const languages = useProjectLanguages().filter((l) => !l.base);

  const toggle = (id: number) =>
    onChange({
      ...value,
      languageIds: value.languageIds.includes(id)
        ? value.languageIds.filter((languageId) => languageId !== id)
        : [...value.languageIds, id],
    });

  return (
    <Box>
      <SwitchWithDescription
        data-cy="document-auto-translate-switch"
        title={t('document_auto_translate_label')}
        description={t('document_auto_translate_hint')}
        checked={value.enabled}
        onSwitch={() => onChange({ ...value, enabled: !value.enabled })}
        disabled={!!disabled}
      />
      {value.enabled && (
        <Box display="grid" mt={1}>
          <Typography variant="subtitle2">
            <T keyName="document_ai_translate_languages" />
          </Typography>
          {languages.map((language) => (
            <FormControlLabel
              key={language.id}
              control={
                <Checkbox
                  checked={value.languageIds.includes(language.id)}
                  onChange={() => toggle(language.id)}
                  disabled={disabled}
                  data-cy="document-auto-translate-language"
                  data-cy-language={language.tag}
                />
              }
              label={language.name}
            />
          ))}
        </Box>
      )}
    </Box>
  );
};
