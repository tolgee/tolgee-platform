import { gcy, gcyAdvanced } from '../../common/shared';

export class E2GitBranchDialog {
  shouldHaveGitBranch(branch: string) {
    gcyAdvanced({ value: 'git-branch-select', branch }).should('exist');
    return this;
  }

  pickGitBranch(branch: string) {
    gcy('git-branch-select').click();
    gcyAdvanced({ value: 'git-branch-select-item', branch }).click();
    return this;
  }

  submit() {
    gcy('git-branch-dialog-submit').click();
    gcy('git-branch-dialog').should('not.exist');
  }
}
