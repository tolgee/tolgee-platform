import { components, operations } from 'tg.service/apiSchema.generated';

type BranchModel = components['schemas']['GitBranchMappingModel'];

export type PushConfirmation =
  operations['pushToGitBranch']['parameters']['query']['confirmed'];

export type StatusKind =
  | 'failing-access'
  | 'failing'
  | 'never'
  | 'paused'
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

export function wasHeld(result: BranchModel, confirmed: PushConfirmation) {
  const state = result.pullRequestState;
  return state === 'PAUSED' || (state === 'APPROVED' && !confirmed);
}

export function statusOf(branch: BranchModel): StatusKind {
  const state = branch.pullRequestState;
  if (branch.lastError === 'git_provider_access_lost') return 'failing-access';
  if (branch.lastError) return 'failing';
  if (state === 'PAUSED') return 'paused';
  if (state === 'APPROVED') return 'approved';
  if (!branch.lastPushedAt || branch.awaitsFirstCommit) return 'never';
  if (state === 'CLOSED' && !branch.hasPendingChanges) return 'closed';
  if (branch.hasPendingChanges && state === 'OPEN') {
    return 'waiting-pull-request';
  }
  if (branch.hasPendingChanges) return 'waiting';
  if (state === 'OPEN') return 'pull-request';
  return 'up-to-date';
}
