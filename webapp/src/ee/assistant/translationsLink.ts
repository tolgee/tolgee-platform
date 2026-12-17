import { LINKS, PARAMS } from 'tg.constants/links';
import { queryEncode } from 'tg.hooks/useUrlSearchState';

export type ShowTranslationsArguments = {
  projectId: number;
  search?: string;
  languages?: string[];
  filterTag?: string[];
  filterNamespace?: string[];
};

export function translationsLink({
  projectId,
  search,
  languages,
  filterTag,
  filterNamespace,
}: ShowTranslationsArguments) {
  const filters = JSON.stringify({ filterTag, filterNamespace });
  return (
    LINKS.PROJECT_TRANSLATIONS.build({ [PARAMS.PROJECT_ID]: projectId }) +
    queryEncode({
      search: search || undefined,
      languages,
      filters: filters === '{}' ? undefined : filters,
    })
  );
}

const strings = (value: unknown) =>
  Array.isArray(value)
    ? value.filter((item): item is string => typeof item === 'string')
    : undefined;

export function parseShowTranslationsArguments(
  args: Record<string, unknown>
): ShowTranslationsArguments | undefined {
  if (typeof args.projectId !== 'number') {
    return undefined;
  }
  return {
    projectId: args.projectId,
    search: typeof args.search === 'string' ? args.search : undefined,
    languages: strings(args.languages),
    filterTag: strings(args.filterTag),
    filterNamespace: strings(args.filterNamespace),
  };
}
