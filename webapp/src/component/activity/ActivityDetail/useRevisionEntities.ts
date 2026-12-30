import { useProject } from 'tg.hooks/useProject';
import { useBranchFromUrlPath } from 'tg.component/branching/useBranchFromUrlPath';
import { useApiInfiniteQuery } from 'tg.service/http/useQueryApi';
import { ActivityModel } from 'tg.component/activity/types';

/** Loads translations first, so that the table does not change under the reader. */
export const useRevisionEntities = (data: ActivityModel, enabled: boolean) => {
  const classes = Object.keys({ ...data.counts, ...data.modifiedEntities });
  const otherClasses = classes.filter((c) => c !== 'Translation');
  const hasTranslations = classes.includes('Translation');
  const hasOther = otherClasses.length > 0 || !hasTranslations;

  const translations = useEntityPages(
    data.revisionId,
    ['Translation'],
    enabled && hasTranslations
  );
  const translationsLoaded =
    !hasTranslations || (translations.isSuccess && !translations.hasNextPage);
  const other = useEntityPages(
    data.revisionId,
    otherClasses.length ? otherClasses : undefined,
    enabled && hasOther && translationsLoaded
  );
  const current = translationsLoaded ? other : translations;

  return {
    entities: [translations, other].flatMap(
      (loadable) =>
        loadable.data?.pages.flatMap(
          (page) => page._embedded?.modifiedEntities ?? []
        ) ?? []
    ),
    isLoading: hasTranslations ? translations.isLoading : other.isLoading,
    isError: current.isError,
    hasMore:
      Boolean(current.hasNextPage) ||
      (hasOther && translationsLoaded && !other.isSuccess),
    loadMore: () => {
      if (!current.isFetching && (current.hasNextPage || current.isError)) {
        current.fetchNextPage();
      }
    },
  };
};

const useEntityPages = (
  revisionId: number,
  filterEntityClass: string[] | undefined,
  enabled: boolean
) => {
  const project = useProject();
  const branch = useBranchFromUrlPath();
  const path = { projectId: project.id, revisionId };
  const query = { size: 40, filterEntityClass, branch };
  return useApiInfiniteQuery({
    url: '/v2/projects/{projectId}/activity/revisions/{revisionId}/modified-entities',
    method: 'get',
    path,
    query,
    options: {
      enabled,
      cacheTime: 0,
      getNextPageParam: ({ page }) =>
        page && page.number! + 1 < page.totalPages!
          ? { path, query: { ...query, page: page.number! + 1 } }
          : null,
    },
  });
};
