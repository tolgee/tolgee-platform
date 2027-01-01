import { BranchMergeFilters } from 'tg.ee.module/branching/merge/types';

export const showsExistingKeysOnlyFilter = (isUpdate: boolean) => !isUpdate;

export const hasApiOnlyFilter = (
  filters: BranchMergeFilters,
  isUpdate: boolean
) =>
  Boolean(
    filters.tag ||
      filters.withoutTag ||
      (filters.existingKeysOnly && !showsExistingKeysOnlyFilter(isUpdate))
  );

export const hasAnyFilter = (filters: BranchMergeFilters) =>
  Boolean(
    filters.reviewedOnly ||
      filters.existingKeysOnly ||
      filters.tag ||
      filters.withoutTag
  );
