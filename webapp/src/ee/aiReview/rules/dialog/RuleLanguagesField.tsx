import { useTranslate } from '@tolgee/react';
import { useFormikContext } from 'formik';

import { useProjectLanguages } from 'tg.hooks/useProjectLanguages';
import { LanguagesFilterField } from 'tg.component/LanguagesFilterField';
import { RuleFormValues } from 'tg.ee.module/aiReview/rules/dialog/useRuleFormValues';

export const RuleLanguagesField = () => {
  const { t } = useTranslate();
  const languages = useProjectLanguages();
  const nonBaseLanguages = languages.filter((language) => !language.base);
  const { values, setFieldValue } = useFormikContext<RuleFormValues>();

  const allTags = nonBaseLanguages.map((language) => language.tag);
  const isAll = !values.noLanguages && values.languageIds.length === 0;
  const selectedTags = values.noLanguages
    ? []
    : isAll
    ? allTags
    : nonBaseLanguages
        .filter((language) => values.languageIds.includes(language.id))
        .map((language) => language.tag);

  function setSelection(tags: string[]) {
    const everything = allTags.every((tag) => tags.includes(tag));
    setFieldValue('noLanguages', tags.length === 0);
    setFieldValue(
      'languageIds',
      everything
        ? []
        : nonBaseLanguages
            .filter((language) => tags.includes(language.tag))
            .map((language) => language.id)
    );
  }

  return (
    <LanguagesFilterField
      label={t('ai_review_rule_form_languages_label', 'Languages')}
      languages={nonBaseLanguages}
      value={selectedTags}
      onChange={setSelection}
      dataCy="ai-review-rule-form-languages"
    />
  );
};
