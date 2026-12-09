import { ReactNode } from 'react';
import {
  Box,
  Checkbox,
  Divider,
  ListItemText,
  MenuItem,
  Select,
  Typography,
} from '@mui/material';
import { useTranslate } from '@tolgee/react';

import { useLanguagesContent } from 'tg.component/common/form/LanguagesSelect/useLanguagesContent';
import { FieldLabel } from 'tg.component/FormField';
import { components } from 'tg.service/apiSchema.generated';

type LanguageModel = components['schemas']['LanguageModel'];

type Props = {
  label: ReactNode;
  languages: LanguageModel[];
  /** Tags of the chosen languages. All of them read as "All languages". */
  value: string[];
  onChange: (tags: string[]) => void;
  dataCy: 'ai-review-rule-form-languages' | 'git-connect-languages';
};

export const LanguagesFilterField = ({
  label,
  languages,
  value,
  onChange,
  dataCy,
}: Props) => {
  const { t } = useTranslate();
  const allTags = languages.map((language) => language.tag);
  const isNone = value.length === 0;
  const isAll = !isNone && allTags.every((tag) => value.includes(tag));

  const languageItems = useLanguagesContent({
    languages,
    value,
    onChange,
    disabledLanguages: undefined,
    enableEmpty: true,
  });

  return (
    // minWidth 0 keeps a long selection from widening the column.
    <Box display="grid" gap={0.5} minWidth={0} data-cy={dataCy}>
      <FieldLabel>{label}</FieldLabel>
      <Select
        multiple
        size="small"
        displayEmpty
        sx={{ width: '100%', minWidth: 0 }}
        value={value}
        renderValue={() => (
          <Typography noWrap color={isNone ? 'text.secondary' : 'text.primary'}>
            {isNone
              ? t('ai_review_rule_form_languages_none', 'Select languages')
              : isAll
              ? t('ai_review_rule_form_languages_all', 'All languages')
              : value.join(', ')}
          </Typography>
        )}
        MenuProps={{ PaperProps: { sx: { minWidth: 200, maxWidth: 280 } } }}
        data-cy="languages-filter-select"
      >
        <MenuItem
          onClick={() => onChange(isAll ? [] : allTags)}
          data-cy="languages-filter-all"
        >
          <Checkbox
            size="small"
            checked={isAll}
            indeterminate={!isAll && !isNone}
          />
          <ListItemText
            primary={t('ai_review_rule_form_languages_all', 'All languages')}
          />
        </MenuItem>
        <Divider />
        {languageItems}
      </Select>
    </Box>
  );
};
