import { login, v2apiFetch } from '../../common/apiCalls/common';
import { branchMergeTestData } from '../../common/apiCalls/testData/testData';
import { waitForGlobalLoading } from '../../common/loading';
import { HOST } from '../../common/constants';
import { gcy } from '../../common/shared';
import { E2BranchesSection } from '../../compounds/branching/E2BranchesSection';
import { E2BranchTranslationsView } from '../../compounds/branching/E2BranchTranslationsView';
import { E2MergeSection } from '../../compounds/branching/E2MergeSection';

describe('Branch merging', () => {
  let projectId: number;
  const mergeSection = new E2MergeSection();
  const branchesSection = new E2BranchesSection();
  const translationsView = new E2BranchTranslationsView();

  const setupTestData = (username: string) => {
    branchMergeTestData.clean();
    branchMergeTestData.generateStandard().then((res) => {
      const project = res.body.projects.find(
        (item) => item.name === 'Project prepared for branch merge tests'
      );
      projectId = project.id;
      login(username);
    });
  };

  beforeEach(() => {
    setupTestData('branch_merge');
  });

  afterEach(() => {
    branchMergeTestData.clean();
  });

  it('merges updates from feature branch to main', () => {
    const updatedValue = 'Updated text from feature branch';

    // 1. Edit translation on feature branch
    translationsView.visitWithBranch(projectId, 'feature');
    waitForGlobalLoading();
    translationsView.editTranslation('shared-update-key', 'en', updatedValue);

    // 2. Initiate merge from branches page
    branchesSection.visit(projectId);
    mergeSection.initiateMergeFromBranches('feature');

    // 3. Verify UPDATE tab shows the change
    mergeSection.assertStats({ modifications: 1 });
    mergeSection.selectTab('UPDATE');
    mergeSection.assertKeyInTab('shared-update-key');

    // 4. Apply merge
    mergeSection.applyMerge();

    // 5. Verify result on main branch
    translationsView.visitWithBranch(projectId, 'main');
    waitForGlobalLoading();
    translationsView.assertTranslationValue(
      'shared-update-key',
      'en',
      updatedValue
    );
  });

  it('merges additions from feature branch to main', () => {
    const newKeyName = 'brand-new-key-from-feature';
    const newKeyValue = 'New translation value';

    // 1. Create a new key on feature branch
    translationsView.visitWithBranch(projectId, 'feature');
    waitForGlobalLoading();
    translationsView.createKey({
      key: newKeyName,
      translation: newKeyValue,
    });
    waitForGlobalLoading();

    // 2. Initiate merge
    branchesSection.visit(projectId);
    mergeSection.initiateMergeFromBranches('feature');

    // 3. Verify ADD tab shows the new key
    mergeSection.selectTab('ADD');
    mergeSection.assertKeyInTab(newKeyName);

    // 4. Apply merge
    mergeSection.applyMerge();

    // 5. Verify new key exists on main branch
    waitForGlobalLoading();
    translationsView.assertKeyExists(newKeyName);
    translationsView.assertTranslationValue(newKeyName, 'en', newKeyValue);
  });

  it('merges deletions from feature branch to main', () => {
    const keyToDelete = 'shared-delete-key';

    // 1. Delete key on feature branch
    translationsView.visitWithBranch(projectId, 'feature');
    waitForGlobalLoading();
    translationsView.deleteKey(keyToDelete);

    // 2. Initiate merge
    branchesSection.visit(projectId);
    mergeSection.initiateMergeFromBranches('feature');

    // 3. Verify DELETE tab shows the deleted key
    mergeSection.assertStats({ deletions: 1 });
    mergeSection.selectTab('DELETE');
    mergeSection.assertKeyInTab(keyToDelete);

    // 4. Apply merge
    mergeSection.applyMerge();

    // 5. Verify key no longer exists on main branch
    waitForGlobalLoading();
    translationsView.assertKeyNotExists(keyToDelete);
  });

  it('resolves conflicts and merges', () => {
    const conflictKey = 'shared-conflict-key';
    const mainValue = 'Modified on main branch';
    const featureValue = 'Modified on feature branch';

    // 1. Modify translation on main branch
    translationsView.visitWithBranch(projectId, 'main');
    waitForGlobalLoading();
    translationsView.editTranslation(conflictKey, 'en', mainValue);

    // 2. Modify the same translation on feature branch with different value
    translationsView.visitWithBranch(projectId, 'feature');
    waitForGlobalLoading();
    translationsView.editTranslation(conflictKey, 'en', featureValue);

    // 3. Initiate merge from feature branch
    branchesSection.visit(projectId);
    mergeSection.initiateMergeFromBranches('feature');

    // 4. Verify CONFLICT tab shows unresolved conflicts
    mergeSection.assertStats({ conflicts: '0/1' });

    // 5. Apply button should be disabled with unresolved conflicts
    mergeSection.assertApplyButtonDisabled();

    // 6. Resolve conflict by accepting source (feature branch version)
    mergeSection.selectTab('CONFLICT');
    mergeSection.assertKeyInTab(conflictKey);
    mergeSection.resolveConflictForKey(conflictKey, 'source');

    // 7. Verify conflict is resolved
    mergeSection.assertStats({ conflicts: '1/1' });
    mergeSection.assertConflictResolved();

    // 8. Apply button should now be enabled
    mergeSection.assertApplyButtonEnabled();

    // 9. Apply merge
    mergeSection.applyMerge();

    // 10. Verify correct resolution applied on main branch
    waitForGlobalLoading();
    translationsView.assertTranslationValue(conflictKey, 'en', featureValue);
  });

  it('re-adds key from source when target key was soft-deleted', () => {
    const keyName = 'shared-update-key';
    const updatedValue = 'Updated after soft-delete on main';

    // 1. Soft-delete the key on main branch
    translationsView.visitWithBranch(projectId, 'main');
    waitForGlobalLoading();
    translationsView.deleteKey(keyName);

    // 2. Edit translation on feature branch
    translationsView.visitWithBranch(projectId, 'feature');
    waitForGlobalLoading();
    translationsView.editTranslation(keyName, 'en', updatedValue);

    // 3. Initiate merge from feature to main
    branchesSection.visit(projectId);
    mergeSection.initiateMergeFromBranches('feature');

    // 4. Verify ADD tab shows the key (soft-deleted = missing from main)
    mergeSection.assertStats({ additions: 1 });
    mergeSection.selectTab('ADD');
    mergeSection.assertKeyInTab(keyName);

    // 5. Apply merge
    mergeSection.applyMerge();

    // 6. Verify key exists on main with updated value
    translationsView.visitWithBranch(projectId, 'main');
    waitForGlobalLoading();
    translationsView.assertKeyExists(keyName);
    translationsView.assertTranslationValue(keyName, 'en', updatedValue);

    // 7. Verify soft-deleted key is still in trash
    cy.intercept('GET', '**/keys/trash*').as('trashLoad');
    cy.visit(`${HOST}/projects/${projectId}/translations/trash`);
    cy.wait('@trashLoad');
    waitForGlobalLoading();
    cy.gcy('trash-row').contains(keyName).should('be.visible');
  });

  it('deletes source branch after merge when option is selected', () => {
    const updatedValue = 'Text to trigger merge';

    // 1. Make a change on feature branch to enable merge
    translationsView.visitWithBranch(projectId, 'feature');
    waitForGlobalLoading();
    translationsView.editTranslation('shared-update-key', 'en', updatedValue);

    // 2. Initiate merge
    branchesSection.visit(projectId);
    mergeSection.initiateMergeFromBranches('feature');
    mergeSection.assertKeyInTab('shared-update-key');

    // 3. Check "delete branch after merge" option
    mergeSection.setDeleteBranchAfterMerge(true);

    // 4. Apply merge
    mergeSection.applyMerge();
    mergeSection.confirmApplyMerge();

    // 5. Navigate to branches list and verify source branch is deleted
    branchesSection.visit(projectId);
    branchesSection.assertBranchNotExists('feature');
  });

  it('excluded changes are not merged and are offered again', () => {
    translationsView.visitWithBranch(projectId, 'feature');
    waitForGlobalLoading();
    translationsView.editTranslation(
      'shared-update-key',
      'en',
      'Included change'
    );
    translationsView.deleteKey('shared-delete-key');

    branchesSection.visit(projectId);
    mergeSection.initiateMergeFromBranches('feature');
    mergeSection.assertStats({ modifications: 1, deletions: 1 });
    mergeSection.assertIncludedCount(2, 2);

    mergeSection.selectTab('DELETE');
    mergeSection.setAllIncluded(false);
    mergeSection.assertIncludedCount(1, 2);
    mergeSection.assertStats({ deletions: 0 });
    mergeSection.selectTab('UPDATE');
    mergeSection.selectTab('DELETE');
    gcy('merge-tab-delete').should('be.visible');

    mergeSection.delayChangeReload();
    mergeSection.setChangeIncluded('shared-delete-key', true);
    mergeSection.assertIncludedCount(2, 2);
    mergeSection.assertStats({ deletions: 1 });
    mergeSection.setChangeIncluded('shared-delete-key', false);
    mergeSection.assertIncludedCount(1, 2);

    gcy('project-branch-merge-delete-branch-checkbox').should('not.exist');
    mergeSection.applyMerge();

    translationsView.visitWithBranch(projectId, 'main');
    waitForGlobalLoading();
    translationsView.assertTranslationValue(
      'shared-update-key',
      'en',
      'Included change'
    );
    translationsView.assertKeyExists('shared-delete-key');

    branchesSection.visit(projectId);
    mergeSection.initiateMergeFromBranches('feature');
    mergeSection.assertStats({ deletions: 1 });
  });

  it('reviewed-only filter holds back keys with unreviewed translations', () => {
    translationsView.visitWithBranch(projectId, 'feature');
    waitForGlobalLoading();
    translationsView.editTranslation(
      'shared-update-key',
      'en',
      'Not reviewed yet'
    );

    branchesSection.visit(projectId);
    mergeSection.initiateMergeFromBranches('feature');
    mergeSection.assertStats({ modifications: 1 });

    mergeSection.setReviewedOnly(true);
    mergeSection.assertStats({ modifications: 0 });
    mergeSection.assertApplyButtonDisabled();

    mergeSection.setReviewedOnly(false);
    mergeSection.assertStats({ modifications: 1 });
    mergeSection.assertApplyButtonEnabled();
  });

  it('existing-keys-only filter holds back new keys', () => {
    translationsView.visitWithBranch(projectId, 'feature');
    waitForGlobalLoading();
    translationsView.createKey({
      key: 'brand-new-key-from-feature',
      translation: 'New translation value',
    });
    waitForGlobalLoading();

    branchesSection.visit(projectId);
    mergeSection.initiateMergeFromBranches('feature');
    mergeSection.assertStats({ additions: 1 });

    mergeSection.setExistingKeysOnly(true);
    mergeSection.assertStats({ additions: 0 });
    mergeSection.assertApplyButtonDisabled();

    mergeSection.setExistingKeysOnly(false);
    mergeSection.assertStats({ additions: 1 });
    mergeSection.assertApplyButtonEnabled();
  });

  it('excluded keys stay excluded when a filter changes', () => {
    translationsView.visitWithBranch(projectId, 'feature');
    waitForGlobalLoading();
    translationsView.editTranslation('shared-update-key', 'en', 'Held back');

    branchesSection.visit(projectId);
    mergeSection.initiateMergeFromBranches('feature');
    mergeSection.selectTab('UPDATE');
    mergeSection.setAllIncluded(false);
    mergeSection.assertIncludedCount(0, 1);

    cy.url().then((url) => {
      mergeSection.setExistingKeysOnly(true);
      gcy('project-branch-merge-filter-existing-keys-only')
        .find('input')
        .should('be.checked');
      mergeSection.assertIncludedCount(0, 1);
      cy.url().should('eq', url);
    });
  });

  it('starts a new preview when the pending one has a tag filter', () => {
    translationsView.visitWithBranch(projectId, 'feature');
    waitForGlobalLoading();
    translationsView.editTranslation('shared-update-key', 'en', 'Not tagged');

    cy.then(() => v2apiFetch(`projects/${projectId}/branches`)).then((res) => {
      const feature = res.body._embedded.branches.find(
        (branch) => branch.name === 'feature'
      );
      v2apiFetch(`projects/${projectId}/branches/merge/preview`, {
        method: 'POST',
        body: { sourceBranchId: feature.id, filters: { tag: 'ready' } },
      });
    });

    branchesSection.visit(projectId);
    mergeSection.initiateMergeFromBranches('feature');
    mergeSection.assertStats({ modifications: 1 });
    mergeSection.assertApplyButtonEnabled();
  });

  it('does not apply a preview that somebody else changed', () => {
    translationsView.visitWithBranch(projectId, 'feature');
    waitForGlobalLoading();
    translationsView.editTranslation('shared-update-key', 'en', 'Not reviewed');

    branchesSection.visit(projectId);
    mergeSection.initiateMergeFromBranches('feature');
    mergeSection.assertStats({ modifications: 1 });
    cy.url().then((url) => {
      const mergeId = url.split('/').pop();
      v2apiFetch(`projects/${projectId}/branches/merge/${mergeId}/exclude`, {
        method: 'PUT',
        body: { excluded: true },
      });
      mergeSection.applyMerge();
      mergeSection.assertIncludedCount(0, 1);
      mergeSection.assertApplyButtonDisabled();
      cy.url().should('eq', url);
    });
  });

  it('shows what somebody else changed after the next own action', () => {
    translationsView.visitWithBranch(projectId, 'feature');
    waitForGlobalLoading();
    translationsView.editTranslation('shared-update-key', 'en', 'Changed');
    translationsView.editTranslation('stable-key', 'en', 'Changed too');

    branchesSection.visit(projectId);
    mergeSection.initiateMergeFromBranches('feature');
    mergeSection.assertIncludedCount(2, 2);
    cy.url().then((url) => {
      const mergePath = `projects/${projectId}/branches/merge/${url
        .split('/')
        .pop()}`;
      v2apiFetch(`${mergePath}/exclude`, {
        method: 'PUT',
        body: { excluded: true },
      });
      mergeSection.setChangeIncluded('stable-key', false);
      mergeSection.assertIncludedCount(0, 2);
      mergeSection.assertChangeIncluded('shared-update-key', false);

      v2apiFetch(`${mergePath}/refresh`, { method: 'POST', body: {} });
      mergeSection.setChangeIncluded('stable-key', true);
      mergeSection.assertIncludedCount(0, 2);
      mergeSection.setChangeIncluded('stable-key', true);
      mergeSection.assertIncludedCount(1, 2);
    });
  });

  it('reloads only the clicked change after an own action', () => {
    translationsView.visitWithBranch(projectId, 'feature');
    waitForGlobalLoading();
    translationsView.editTranslation('shared-update-key', 'en', 'Changed');

    branchesSection.visit(projectId);
    mergeSection.initiateMergeFromBranches('feature');
    mergeSection.assertIncludedCount(1, 1);
    cy.intercept('GET', /\/branches\/merge\/\d+\/changes\?/).as('changeList');
    cy.intercept('GET', /\/branches\/merge\/\d+\/changes\/\d+/).as('oneChange');
    mergeSection.setChangeIncluded('shared-update-key', false);
    cy.wait('@oneChange');
    mergeSection.assertIncludedCount(0, 1);
    cy.get('@changeList.all').should('have.length', 0);
  });
});
