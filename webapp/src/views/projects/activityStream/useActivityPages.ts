import { useEffect, useMemo } from 'react';
import { UseInfiniteQueryResult } from 'react-query';
import { useInView } from 'react-intersection-observer';
import { components } from 'tg.service/apiSchema.generated';
import { ProjectActivityModel } from 'tg.component/activity/types';

export type ActivityPage =
  components['schemas']['PagedModelProjectActivityModel'];

export const useActivityPages = (
  loadable: UseInfiniteQueryResult<ActivityPage>,
  { empty, rootMargin }: { empty: boolean; rootMargin: string }
) => {
  const { ref: loaderRef, inView } = useInView({ rootMargin });

  useEffect(() => {
    if (!empty && inView && loadable.hasNextPage) loadable.fetchNextPage();
  }, [empty, inView, loadable.data]);

  const items = useMemo(
    () => (empty ? [] : getUniqueItems(loadable.data?.pages ?? [])),
    [loadable.data, empty]
  );

  const isLoading =
    loadable.isLoading ||
    (!empty && !items.length && loadable.isPreviousData && loadable.isFetching);

  return { items, isLoading, loaderRef };
};

export const getUniqueItems = (
  pages: ActivityPage[]
): ProjectActivityModel[] => {
  const items = pages.flatMap((p) => p._embedded?.activities ?? []);
  return [...new Map(items.map((item) => [item.revisionId, item])).values()];
};
