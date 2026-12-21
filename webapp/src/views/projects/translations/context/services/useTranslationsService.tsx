import { useEffect, useMemo, useState } from 'react';
import { InfiniteData } from 'react-query';
import { useDebouncedCallback } from 'use-debounce';
import { T } from '@tolgee/react';
import {
  useApiInfiniteQuery,
  useApiMutation,
} from 'tg.service/http/useQueryApi';
import { components, operations } from 'tg.service/apiSchema.generated';
import { useUrlSearchState } from 'tg.hooks/useUrlSearchState';
import { useUrlSearchArray } from 'tg.hooks/useUrlSearch';
import { projectPreferencesService } from 'tg.service/ProjectPreferencesService';
import { putBaseLangFirst } from 'tg.fixtures/putBaseLangFirst';
import { useMessage } from 'tg.hooks/useSuccessMessage';

import {
  ChangeScreenshotNum,
  KeyUpdateData,
  UpdateTranslation,
  ValueUpdate,
} from '../types';
import { PrefilterType } from '../../prefilters/usePrefilter';
import { useConfig } from 'tg.globalContext/helpers';
import { useTranslationFiltersService } from './useTranslationFilterService';
import {
  buildSearchRequestParams,
  getReferencedLanguageTags,
} from '../../searchQuery/buildSearchRequestParams';
import { addSearchedIfMissing } from '../../searchQuery/addSearchedIfMissing';
import { adoptFetchedLanguages } from '../../searchQuery/adoptFetchedLanguages';

const PAGE_SIZE = 60;

type TranslationsQueryType =
  operations['getTranslations_1']['parameters']['query'];
export type DeletableKeyWithTranslationsModelType =
  components['schemas']['KeyWithTranslationsModel'] & { deleted?: boolean };
type TranslationsResponse =
  components['schemas']['KeysWithTranslationsPageModel'];
type TranslationModel = components['schemas']['TranslationViewModel'];

type Props = {
  projectId: number;
  branchName?: string;
  keyName?: string;
  keyNamespace?: string;
  keyId?: number;
  initialLangs: string[] | null | undefined;
  pageSize?: number;
  updateLocalStorageLanguages?: boolean;
  baseLang: string | undefined;
  prefilter?: PrefilterType;
  allLanguageTags?: string[];
  qaChecksEnabled: boolean;
};

const addBaseIfMissing = (languages: string[] | undefined, base: string) => {
  if (!base) {
    throw new Error('Missing base language');
  }
  if (languages && languages.length > 0 && !languages.includes(base)) {
    return [...languages, base];
  }
  return languages;
};

const shaveBy = (
  largerSet: string[] | undefined,
  smallerSet: string[] | undefined
) => {
  if (!largerSet || !smallerSet) {
    return largerSet;
  }
  return largerSet.filter((i) => smallerSet.includes(i));
};

const flattenKeys = (
  data: InfiniteData<TranslationsResponse>
): DeletableKeyWithTranslationsModelType[] =>
  data?.pages.filter(Boolean).flatMap((p) => p._embedded?.keys || []) || [];

export const useTranslationsService = (props: Props) => {
  const config = useConfig();
  const { qaChecksEnabled } = props;

  const [order, setOrder] = useUrlSearchState('order', {
    defaultVal: 'keyName',
  });

  const [_, setUrlLanguages] = useUrlSearchState('languages', {});

  const [urlSearch, _setUrlSearch] = useUrlSearchState('search', {
    defaultVal: '',
  });

  const messaging = useMessage();

  const [search, _setSearch] = useState(urlSearch);
  const [languages, _setLanguages] = useState<string[] | undefined>(
    props.initialLangs || undefined
  );

  const urlLanguages = useUrlSearchArray().languages;
  const urlLanguagesKey = urlLanguages?.join(',');
  useEffect(() => {
    if (!urlLanguages?.length) {
      return;
    }
    const limit = config.translationsViewLanguagesLimit;
    const linked =
      limit >= 0 ? urlLanguages.slice(0, limit) : [...urlLanguages];
    if (linked.join(',') === languages?.join(',')) {
      return;
    }
    _setLanguages(linked);
    updateQuery({ languages: linked });
  }, [urlLanguagesKey]);

  const [manuallyInserted, setManuallyInserted] = useState(0);

  const [query, setQuery] = useState<Omit<TranslationsQueryType, 'search'>>({
    size: props.pageSize || PAGE_SIZE,
    languages: props.initialLangs || [],
  });

  useEffect(() => {
    const timer = setTimeout(() => {
      if (query.languages?.toString() !== languages?.toString()) {
        updateQuery({ languages });
      }
    }, 500);
    return () => clearTimeout(timer);
  }, [languages]);

  const [fixedTranslations, setFixedTranslations] = useState<
    DeletableKeyWithTranslationsModelType[] | undefined
  >();

  const path = useMemo(
    () => ({ projectId: props.projectId }),
    [props.projectId]
  );

  const {
    filters,
    filtersQuery,
    addFilter,
    removeFilter,
    setFilters,
    clearFiltersForRemovedLanguages,
  } = useTranslationFiltersService({
    selectedLanguages: query.languages,
    baseLang: props.baseLang,
  });

  const filterNamespace =
    props.keyNamespace !== undefined
      ? [props.keyNamespace]
      : filtersQuery.filterNamespace;

  const searchParams = useMemo(
    () =>
      buildSearchRequestParams(
        urlSearch as string | undefined,
        props.allLanguageTags ?? []
      ),
    [urlSearch, props.allLanguageTags]
  );

  const referencedLanguageTags = useMemo(
    () => getReferencedLanguageTags(searchParams),
    [searchParams]
  );

  const requestQuery: TranslationsQueryType = {
    ...query,
    languages: addSearchedIfMissing(
      addBaseIfMissing(query.languages, props.baseLang!),
      referencedLanguageTags,
      props.baseLang!
    ),
    ...filtersQuery,
    filterKeyName: props.keyName ? [props.keyName] : undefined,
    filterNamespace,
    filterKeyId: props.keyId ? [props.keyId] : undefined,
    ...searchParams,
    filterRevisionId:
      props.prefilter?.activity !== undefined
        ? [props.prefilter.activity]
        : undefined,
    filterFailedKeysOfJob: props.prefilter?.failedJob,
    filterNotification: props.prefilter?.notification,
    filterSummaryFrom: props.prefilter?.summary?.from,
    filterSummaryTo: props.prefilter?.summary?.to,
    filterSummaryType: props.prefilter?.summary?.type,
    filterTaskNumber:
      props.prefilter?.task !== undefined ? [props.prefilter.task] : undefined,
    // the task filter is hidden while prefiltered by a task, so it must not apply unseen
    filterTaskInLang:
      props.prefilter?.task !== undefined
        ? undefined
        : filtersQuery.filterTaskInLang,
    filterTaskKeysNotDone: props.prefilter?.taskFilterNotDone || undefined,
    branch: props.branchName,
    sort: ['keyNamespace', order, 'keyId'],
    includeQaIssues: qaChecksEnabled,
  };

  const translations = useApiInfiniteQuery({
    url: '/v2/projects/{projectId}/translations',
    method: 'get',
    path,
    query: requestQuery,
    options: {
      // deep-linked queries like ?search=de:foo parse correctly only once the
      // project languages are known; without a search term the requests may
      // run in parallel
      enabled: !urlSearch || props.allLanguageTags !== undefined,
      cacheTime: 0,
      keepPreviousData: true,
      getNextPageParam: (lastPage) => {
        if (
          lastPage.nextCursor &&
          lastPage._embedded?.keys?.length === PAGE_SIZE
        ) {
          return {
            path,
            query: {
              ...requestQuery,
              cursor: lastPage.nextCursor,
            },
          };
        }
      },
      onSuccess(data) {
        const flatKeys = flattenKeys(data);

        const searchInjectedTags = referencedLanguageTags.filter(
          (tag) => !query.languages?.includes(tag)
        );
        const selectedLanguages = adoptFetchedLanguages({
          fetchedTags: data.pages[0].selectedLanguages.map((l) => l.tag),
          currentSelection: languages,
          searchInjectedTags,
        });
        if (
          selectedLanguages &&
          query.languages?.toString() !== selectedLanguages.toString()
        ) {
          // update language selection to the fetched one
          // if there are some languages which are not permitted or were deleted
          _setLanguages(() => selectedLanguages);
          projectPreferencesService.setForProject(
            props.projectId,
            selectedLanguages
          );
        }

        if (data?.pages.length === 1) {
          // reset fixed translations when fetching first page
          setFixedTranslations(flatKeys);
          setManuallyInserted(0);
        } else {
          setFixedTranslations((fixedTranslations) => {
            // add only nonexistent keys
            const newKeys =
              flatKeys.filter(
                (k) => !fixedTranslations?.find((ft) => ft.keyId === k.keyId)
              ) || [];
            return [...(fixedTranslations || []), ...newKeys];
          });
        }
      },
    },
  });

  const currentFetchedLangs = useMemo(() => {
    const langs = shaveBy(
      translations.data?.pages[0]?.selectedLanguages.map((l) => l.tag),
      languages
    );

    if (languages) {
      // sort selected languages
      langs?.sort((l1, l2) => languages!.indexOf(l1) - languages!.indexOf(l2));
    }
    return langs;
  }, [translations.data]);

  // memoize so we keep the same reference when possible
  const [selectedLanguages, translationsLanguages] = useMemo(
    () => [
      putBaseLangFirst(languages || currentFetchedLangs, props.baseLang),
      putBaseLangFirst(currentFetchedLangs, props.baseLang),
    ],
    [languages, currentFetchedLangs, props.baseLang]
  );

  const allIds = useApiMutation({
    url: '/v2/projects/{projectId}/translations/select-all',
    method: 'get',
  });

  const getAllIds = () =>
    allIds.mutateAsync({
      path: { projectId: props.projectId },
      query: requestQuery,
    });

  const insertAsFirst = (data: DeletableKeyWithTranslationsModelType) => {
    setFixedTranslations((translations) => [data, ...(translations || [])]);
    setManuallyInserted((num) => num + 1);
  };

  const refetchTranslations = (callback?: () => any) => {
    return new Promise<void>((resolve) => {
      // force refetch from first page
      translations.remove();
      callback?.();
      window?.scrollTo(0, 0);
      setTimeout(() => {
        // make sure that we are refetching, but prevent double fetch
        translations.refetch().then(() => resolve());
      });
    });
  };

  const setUrlSearch = (value: string) => {
    refetchTranslations(() => {
      _setUrlSearch(value);
      _setSearch(value);
    });
  };

  const setUrlSearchDelayed = useDebouncedCallback((value: string) => {
    refetchTranslations(() => {
      _setUrlSearch(value);
    });
  }, 500);

  const setSearch = (value: string) => {
    _setSearch(value);
    setUrlSearchDelayed(value);
  };

  const setLanguages = (value: string[] | undefined) => {
    const limit = config.translationsViewLanguagesLimit;
    if (limit >= 0 && value && value.length > limit) {
      messaging.error(
        <T
          keyName="translations_languages_limit_reached_plural"
          params={{ max: limit }}
        />
      );
      if (value.length - limit > 1) {
        // handle edge case when limit was lowered and user had more languages selected
        value = value.slice(0, limit);
      } else {
        return;
      }
    }
    if (props.updateLocalStorageLanguages) {
      projectPreferencesService.setForProject(props.projectId, value);
    }
    // override url languages
    setUrlLanguages(undefined);
    _setLanguages(value?.length ? value : undefined);
  };

  const updateQuery = (q: Partial<typeof query>) => {
    refetchTranslations(() => {
      const combined = { ...query, ...q };
      clearFiltersForRemovedLanguages(combined.languages);
      setQuery(combined);
    });
  };

  const updateTranslationKeys = (data: KeyUpdateData[]) => {
    setFixedTranslations((fixedTranslations) => {
      let result = fixedTranslations;
      data.forEach((mod) => {
        result = result?.map((k) => {
          if (k.keyId === mod.keyId) {
            const value =
              typeof mod.value === 'function' ? mod.value(k) : mod.value;
            return { ...k, ...value };
          } else {
            return k;
          }
        });
      });
      return result;
    });
  };

  const updateScreenshots = (data: ChangeScreenshotNum) =>
    updateTranslationKeys([
      {
        keyId: data.keyId,
        value: (existing) => {
          const value =
            typeof data.screenshots === 'function'
              ? data.screenshots(existing.screenshots || [])
              : data.screenshots;
          return {
            screenshots: value,
            screenshotCount: value.length,
          };
        },
      },
    ]);

  const changeTranslations = (data: TranslationMod[]) => {
    setFixedTranslations((fixedTranslations) => {
      const modsByKey = groupModsByKey(data);
      return fixedTranslations?.map((k) =>
        applyMods(k, modsByKey.get(k.keyId))
      );
    });
  };

  const updateTranslation = (data: UpdateTranslation) => {
    changeTranslations([
      { keyId: data.keyId, language: data.lang, value: data.data },
    ]);
  };

  const totalCount = translations.data?.pages[0].page?.totalElements;

  return {
    isLoading: translations.isLoading,
    isFetching: translations.isFetching,
    isFetchingNextPage: translations.isFetchingNextPage,
    isLoadingAllIds: allIds.isLoading,
    hasNextPage: translations.hasNextPage,
    query,
    order,
    filters,
    fetchNextPage: translations.fetchNextPage,
    selectedLanguages,
    translationsLanguages,
    data: translations.data,
    dataUpdatedAt: translations.dataUpdatedAt,
    fixedTranslations,
    totalCount:
      totalCount !== undefined ? totalCount + manuallyInserted : undefined,
    refetchTranslations,
    changeTranslations,
    updateQuery,
    search,
    setSearch,
    setLanguages,
    setUrlSearch,
    setOrder,
    updateTranslationKeys,
    updateTranslation,
    insertAsFirst,
    urlSearch: urlSearch as string | undefined,
    updateScreenshots,
    getAllIds,
    addFilter,
    removeFilter,
    setFilters,
  };
};

type TranslationMod = {
  keyId: number;
  language: string;
  value: ValueUpdate<Partial<TranslationModel>> | undefined;
};

const groupModsByKey = (data: TranslationMod[]) => {
  const modsByKey = new Map<number, TranslationMod[]>();
  data.forEach((mod) => {
    const list = modsByKey.get(mod.keyId);
    if (list) {
      list.push(mod);
    } else {
      modsByKey.set(mod.keyId, [mod]);
    }
  });
  return modsByKey;
};

const applyMods = (
  key: DeletableKeyWithTranslationsModelType,
  mods: TranslationMod[] | undefined
) => {
  if (!mods) {
    return key;
  }
  let result = key;
  mods.forEach((mod) => {
    const value =
      typeof mod.value === 'function'
        ? mod.value(result.translations[mod.language])
        : mod.value;
    result = {
      ...result,
      translations: {
        ...result.translations,
        [mod.language]: mod.value
          ? {
              ...result.translations[mod.language],
              ...value,
            }
          : (undefined as any),
      },
    };
  });
  return result;
};
