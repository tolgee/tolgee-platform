import { useState } from 'react';
import {
  Checkbox,
  ListItemText,
  MenuItem,
  Divider,
  Tooltip,
} from '@mui/material';
import { T, useTranslate } from '@tolgee/react';

import { putBaseLangFirst } from 'tg.fixtures/putBaseLangFirst';
import { components } from 'tg.service/apiSchema.generated';
import { messageService } from 'tg.service/MessageService';

export type LanguageModel = Pick<
  components['schemas']['LanguageModel'],
  'id' | 'tag' | 'name'
> & { base?: boolean };

const LanguageName = ({ name }: { name: string }) => {
  const [showTooltip, setShowTooltip] = useState(false);

  const handleMouseEnter = (event: React.MouseEvent<HTMLElement>) => {
    setShowTooltip(
      event.currentTarget.scrollWidth > event.currentTarget.clientWidth
    );
  };

  return (
    <Tooltip
      title={name}
      placement="right"
      open={showTooltip}
      onClose={() => setShowTooltip(false)}
    >
      <ListItemText
        primary={name}
        primaryTypographyProps={{
          onMouseEnter: handleMouseEnter,
          onMouseLeave: () => setShowTooltip(false),
        }}
        sx={(theme) => ({
          '& .MuiListItemText-primary': {
            overflow: 'hidden',
            textOverflow: 'ellipsis',
            whiteSpace: 'nowrap',
            [theme.breakpoints.down('sm')]: {
              whiteSpace: 'normal',
              textOverflow: 'unset',
              overflow: 'visible',
            },
          },
        })}
      />
    </Tooltip>
  );
};

type Props = {
  onChange: (value: string[]) => void;
  languages: LanguageModel[];
  value: string[];
  disabledLanguages: number[] | undefined;
  enableEmpty?: boolean;
  context?: string;
};

export const useLanguagesContent = ({
  languages,
  value,
  onChange,
  disabledLanguages,
  enableEmpty,
  context,
}: Props) => {
  const { t } = useTranslate();

  const availableLanguages = languages.filter(
    (lang) => !disabledLanguages?.includes(lang.id)
  );
  const allSelected = availableLanguages.every((lang) =>
    value.includes(lang.tag)
  );

  const handleLanguageChange = (lang: string) => () => {
    const baseLang = languages.find((l) => l.base)?.tag;
    const result = value.includes(lang)
      ? value.filter((l) => l !== lang)
      : putBaseLangFirst([...value, lang], baseLang);

    if (!result?.length && !enableEmpty) {
      messageService.error(<T keyName="set_at_least_one_language_error" />);
      return;
    }
    onChange(result || []);
  };

  const handleToggleAll = () => {
    if (allSelected && enableEmpty) {
      onChange([]);
      return;
    }
    const baseLang = languages.find((l) => l.base)?.tag;
    const result = putBaseLangFirst(
      availableLanguages.map((lang) => lang.tag),
      baseLang
    );
    onChange(result || []);
  };

  const handleSelectNone = () => {
    if (!enableEmpty) {
      messageService.error(<T keyName="set_at_least_one_language_error" />);
      return;
    }
    onChange([]);
  };

  const isBatchOperation = context === 'batch-operations';
  const isTranslations = context === 'translations';

  const baseLang = languages.find((l) => l.base)?.tag;
  const isOnlyBaseSelected = value.length === 1 && value[0] === baseLang;

  const handleSelectBase = () => {
    if (baseLang) {
      onChange([baseLang]);
    }
  };

  const languageItems = languages.map((lang) => (
    <MenuItem
      key={lang.tag}
      value={lang.tag}
      data-cy="translations-language-select-item"
      data-cy-tag={lang.tag}
      onClick={handleLanguageChange(lang.tag)}
      disabled={disabledLanguages?.includes(lang.id)}
      role="menuitemcheckbox"
      aria-checked={value.includes(lang.tag)}
    >
      <Checkbox checked={value?.includes(lang.tag)} size="small" />
      <LanguageName name={lang.name} />
    </MenuItem>
  ));

  if (isTranslations) {
    return [
      <MenuItem
        key="select-all"
        onClick={handleToggleAll}
        data-cy="translations-language-select-all"
        role="menuitemcheckbox"
        aria-checked={allSelected}
      >
        <Checkbox checked={allSelected} size="small" />
        <ListItemText primary={t('languages_permitted_list_select_all')} />
      </MenuItem>,
      ...(baseLang
        ? [
            <MenuItem
              key="select-base"
              onClick={handleSelectBase}
              data-cy="translations-language-select-base"
              role="menuitemcheckbox"
              aria-checked={isOnlyBaseSelected}
            >
              <Checkbox checked={isOnlyBaseSelected} size="small" />
              <ListItemText primary={t('languages_select_base_language')} />
            </MenuItem>,
          ]
        : []),
      <Divider key="divider" />,
      ...languageItems,
    ];
  }

  if (isBatchOperation) {
    return [
      <MenuItem
        key="select-all"
        onClick={handleToggleAll}
        data-cy="translations-language-select-all"
        role="menuitemcheckbox"
        aria-checked={allSelected}
      >
        <Checkbox checked={allSelected} size="small" />
        <ListItemText primary={t('languages_permitted_list_select_all')} />
      </MenuItem>,
      <MenuItem
        key="select-none"
        onClick={handleSelectNone}
        data-cy="translations-language-select-none"
      >
        <Checkbox checked={false} size="small" />
        <ListItemText primary={t('llm_provider_form_select_priority_none')} />
      </MenuItem>,
      <Divider key="divider" />,
      ...languageItems,
    ];
  }

  return languageItems;
};
