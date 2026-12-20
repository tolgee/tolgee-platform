import { BranchMergeModel } from 'tg.ee.module/branching/merge/types';

export const countIncludedChanges = (merge: BranchMergeModel) =>
  merge.keyAdditionsCount +
  merge.keyModificationsCount +
  merge.keyDeletionsCount +
  merge.keyUnresolvedConflictsCount +
  merge.keyResolvedConflictsCount;

export const countAllChanges = (merge: BranchMergeModel) =>
  countIncludedChanges(merge) + merge.keyExcludedCount;
