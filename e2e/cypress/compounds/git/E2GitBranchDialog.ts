import { gcy, gcyAdvanced } from '../../common/shared';

export class E2GitBranchDialog {
  shouldHaveGitBranch(branch: string) {
    gcyAdvanced({ value: 'git-branch-dialog-git-branch', branch }).should(
      'exist'
    );
    return this;
  }

  pickGitBranch(branch: string) {
    gcy('git-branch-dialog-git-branch').click();
    gcyAdvanced({ value: 'git-branch-dialog-git-branch-item', branch }).click();
    return this;
  }

  submit() {
    gcy('git-branch-dialog-submit').click();
    gcy('git-branch-dialog').should('not.exist');
  }
}
