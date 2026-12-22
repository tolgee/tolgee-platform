import { describe, expect, it } from 'vitest';

import {
  confirmationOf,
  statusOf,
} from 'tg.ee.module/developer/git/gitBranchState';
import { components } from 'tg.service/apiSchema.generated';

type BranchModel = components['schemas']['GitBranchMappingModel'];

const branch = (fields: Partial<BranchModel>): BranchModel => ({
  id: 1,
  gitBranch: 'main',
  pushMethod: 'PULL_REQUEST',
  hasPendingChanges: true,
  changedInGit: false,
  pullRequestChanges: 0,
  lastPushedAt: 1,
  ...fields,
});

describe('confirmationOf', () => {
  it('asks to replace the edits made in Git also after a failed push', () => {
    const failed = branch({
      changedInGit: true,
      lastError: 'git_provider_request_failed',
    });

    expect(statusOf(failed)).toBe('failing');
    expect(confirmationOf(statusOf(failed), failed)).toBe('REPLACE_COMMITS');
  });

  it('asks nothing for a failed push of a branch nobody changed in Git', () => {
    const failed = branch({ lastError: 'git_provider_request_failed' });

    expect(confirmationOf(statusOf(failed), failed)).toBeUndefined();
  });
});
