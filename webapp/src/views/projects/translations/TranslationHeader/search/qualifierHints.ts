import { canLanguageScope } from '../../searchQuery/parseSearchQuery';

export const QUALIFIER_HINTS = {
  key: {
    // @tolgee-key translations_search_help_key
    keyName: 'translations_search_help_key',
  },
  description: {
    // @tolgee-key translations_search_help_description
    keyName: 'translations_search_help_description',
  },
  namespace: {
    // @tolgee-key translations_search_help_namespace
    keyName: 'translations_search_help_namespace',
  },
  translation: {
    // @tolgee-key translations_search_help_translation
    keyName: 'translations_search_help_translation',
  },
  comment: {
    // @tolgee-key translations_search_help_comment
    keyName: 'translations_search_help_comment',
  },
  language: {
    // @tolgee-key translations_search_help_language
    keyName: 'translations_search_help_language',
  },
} as const;

export const pickLanguageExampleTag = (languageTags: string[]): string =>
  languageTags.find(canLanguageScope) ?? 'de';
