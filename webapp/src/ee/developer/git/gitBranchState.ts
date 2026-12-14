import { components, operations } from 'tg.service/apiSchema.generated';

type BranchModel = components['schemas']['GitBranchMappingModel'];

export type PushConfirmation =
  operations['pushToGitBranch']['parameters']['query']['confirmed'];

export type StatusKind =
  | 'failing-access'
  | 'failing'
  | 'never'
  | 'paused'
  | 'changed-in-git'
  | 'approved'
  | 'closed'
  | 'waiting-pull-request'
  | 'waiting'
  | 'pull-request'
  | 'up-to-date';

function isHeldState(state: BranchModel['pullRequestState']) {
  return state === 'APPROVED' || state === 'PAUSED';
}

export function isOpenState(state: BranchModel['pullRequestState']) {
  return state === 'OPEN' || isHeldState(state);
}

/**
 * The provider is asked about these branches when the list is opened: their pull request is
 * open, or they are up to date and someone may have changed their files in Git. A failing branch
 * with nothing waiting is asked about too, because no push is due that could end its failure.
 */
export function isChecked(branch: BranchModel) {
  const status = statusOf(branch);
  const isFailing = status === 'failing' || status === 'failing-access';
  return (
    isOpenState(branch.pullRequestState) ||
    status === 'up-to-date' ||
    status === 'changed-in-git' ||
    (isFailing && !branch.hasPendingChanges && Boolean(branch.lastPushedAt))
  );
}

export function wasHeld(result: BranchModel, confirmed: PushConfirmation) {
  const state = result.pullRequestState;
  if (result.changedInGit) return true;
  return state === 'PAUSED' || (state === 'APPROVED' && !confirmed);
}

export function statusOf(branch: BranchModel): StatusKind {
  const state = branch.pullRequestState;
  if (branch.lastError === 'git_provider_access_lost') return 'failing-access';
  if (branch.lastError) return 'failing';
  if (state === 'PAUSED') return 'paused';
  if (branch.changedInGit) return 'changed-in-git';
  if (state === 'APPROVED') return 'approved';
  if (!branch.lastPushedAt) return 'never';
  if (state === 'CLOSED' && !branch.hasPendingChanges) return 'closed';
  if (branch.hasPendingChanges && state === 'OPEN') {
    return 'waiting-pull-request';
  }
  if (branch.hasPendingChanges) return 'waiting';
  if (state === 'OPEN') return 'pull-request';
  return 'up-to-date';
}
