import { waitForGlobalLoading } from '../../common/loading';
import { confirmStandard, gcy, gcyAdvanced } from '../../common/shared';
import { E2BranchesSection } from './E2BranchesSection';

export class E2MergeSection {
  initiateMergeFromBranches(branchName: string) {
    gcy('project-settings-branch-item-name')
      .contains(branchName)
      .scrollIntoView()
      .should('be.visible')
      .closestDcy('project-settings-branch-item')
      .findDcy('project-settings-branches-merge-into-button')
      .click();
  }

  initiateUpdateFromBranches(branchName: string) {
    new E2BranchesSection()
      .getBranchItem(branchName)
      .findDcy('project-settings-branches-update-from-button')
      .click();
    waitForGlobalLoading();
  }

  assertDetailVisible() {
    gcy('project-branch-merge-detail').should('be.visible');
  }

  assertStayedOnBranchList() {
    gcy('notistack-snackbar').should('be.visible');
    cy.url().should('not.include', '/merge/');
  }

  assertNothingToMerge() {
    gcy('project-branch-merge-empty').should('be.visible');
    gcy('project-branch-merge-apply').should('not.exist');
  }

  goBackToBranches() {
    gcy('project-branch-merge-back').click();
  }

  confirmMergeCreation() {
    // Confirm the merge creation dialog
    gcy('global-confirmation-confirm').should('be.visible').click();
    // Wait for merge creation to complete
    waitForGlobalLoading();
    // After confirming, we should be redirected to the merge detail page
    this.assertDetailVisible();
  }

  assertStats({
    additions,
    modifications,
    deletions,
    conflicts,
  }: {
    additions?: number;
    modifications?: number;
    deletions?: number;
    conflicts?: string;
  }) {
    if (additions !== undefined) {
      gcy('merge-stat-additions-count').should('contain', additions.toString());
    }
    if (modifications !== undefined) {
      gcy('merge-stat-modifications-count').should(
        'contain',
        modifications.toString()
      );
    }
    if (deletions !== undefined) {
      gcy('merge-stat-deletions-count').should('contain', deletions.toString());
    }
    if (conflicts !== undefined) {
      gcy('merge-stat-conflicts-count').should('contain', conflicts);
    }
  }

  selectTab(type: 'CONFLICT' | 'ADD' | 'UPDATE' | 'DELETE') {
    const tabSelectors = {
      CONFLICT: 'merge-tab-conflict',
      ADD: 'merge-tab-add',
      UPDATE: 'merge-tab-update',
      DELETE: 'merge-tab-delete',
    } as const;
    gcy(tabSelectors[type]).click();
    waitForGlobalLoading();
  }

  assertKeyInTab(keyName: string) {
    gcy('project-branch-merge-change')
      .findDcy('translations-key-name')
      .contains(keyName)
      .should('be.visible');
  }

  resolveConflictForKey(keyName: string, resolution: 'source' | 'target') {
    const changeCard = gcy('project-branch-merge-change')
      .findDcy('translations-key-name')
      .contains(keyName)
      .closest('[data-cy="project-branch-merge-change"]');

    const acceptButtons = changeCard.findDcy('project-branch-merge-accept');
    const buttonIndex = resolution === 'source' ? 0 : 1;
    acceptButtons.eq(buttonIndex).click();
    waitForGlobalLoading();
  }

  assertConflictResolved() {
    // Check for the green "Accepted" chip which appears after resolution
    cy.contains('Accepted').should('be.visible');
  }

  setDeleteBranchAfterMerge(checked: boolean) {
    gcy('project-branch-merge-delete-branch-checkbox').then(($checkbox) => {
      const isChecked = $checkbox.is(':checked');
      if (isChecked !== checked) {
        cy.wrap($checkbox).click();
      }
    });
  }

  applyMerge() {
    gcy('project-branch-merge-apply').click();
    waitForGlobalLoading();
  }

  confirmApplyMerge() {
    confirmStandard();
  }

  assertApplyButtonEnabled() {
    gcy('project-branch-merge-apply').should('not.be.disabled');
  }

  assertApplyButtonDisabled() {
    gcy('project-branch-merge-apply').should('be.disabled');
  }

  setChangeIncluded(keyName: string, included: boolean) {
    gcyAdvanced({ value: 'project-branch-merge-change', 'key-name': keyName })
      .findDcy('project-branch-merge-change-include')
      .find('input')
      .should('be.enabled')
      .then(($input) => {
        if ($input.is(':checked') !== included) cy.wrap($input).click();
      });
    waitForGlobalLoading();
  }

  assertChangeIncluded(keyName: string, included: boolean) {
    gcyAdvanced({ value: 'project-branch-merge-change', 'key-name': keyName })
      .findDcy('project-branch-merge-change-include')
      .find('input')
      .should(included ? 'be.checked' : 'not.be.checked');
  }

  setAllIncluded(included: boolean) {
    gcy('project-branch-merge-include-all')
      .find('input')
      .should('be.enabled')
      .then(($input) => {
        if ($input.is(':checked') !== included) cy.wrap($input).click();
      });
    waitForGlobalLoading();
  }

  setReviewedOnly(on: boolean) {
    this.setSwitch('project-branch-merge-filter-reviewed-only', on);
  }

  setExistingKeysOnly(on: boolean) {
    this.setSwitch('project-branch-merge-filter-existing-keys-only', on);
  }

  private setSwitch(
    dataCy:
      | 'project-branch-merge-filter-reviewed-only'
      | 'project-branch-merge-filter-existing-keys-only',
    on: boolean
  ) {
    gcy(dataCy)
      .find('input')
      .should('be.enabled')
      .then(($input) => {
        if ($input.is(':checked') !== on) cy.wrap($input).click();
      });
    waitForGlobalLoading();
    this.assertDetailVisible();
  }

  delayChangeReload() {
    cy.intercept('GET', /\/branches\/merge\/\d+\/changes\/\d+/, (req) => {
      req.on('response', (res) => {
        res.setDelay(1500);
      });
    });
  }

  assertIncludedCount(included: number, total: number) {
    gcy('project-branch-merge-included-count')
      .should('have.attr', 'data-cy-included', String(included))
      .and('have.attr', 'data-cy-total', String(total));
  }
}
