import { login } from '../../common/apiCalls/common';
import { branchMergeTestData } from '../../common/apiCalls/testData/testData';
import { waitForGlobalLoading } from '../../common/loading';
import { gcy } from '../../common/shared';
import { E2BranchesSection } from '../../compounds/branching/E2BranchesSection';
import { E2BranchTranslationsView } from '../../compounds/branching/E2BranchTranslationsView';
import { E2MergeSection } from '../../compounds/branching/E2MergeSection';

describe('Branch update', () => {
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

  it('starts an update of the feature branch from main', () => {
    translationsView.visitWithBranch(projectId, 'main');
    waitForGlobalLoading();
    translationsView.editTranslation(
      'shared-update-key',
      'en',
      'Hotfix on main'
    );

    branchesSection.visit(projectId);
    mergeSection.initiateUpdateFromBranches('feature');

    mergeSection.assertDetailVisible();
    mergeSection.assertStats({ modifications: 1 });
    gcy('project-branch-merge-detail').should(
      'have.attr',
      'data-cy-direction',
      'update'
    );
    gcy('project-branch-merge-filter-reviewed-only').should('exist');
    gcy('project-branch-merge-filter-existing-keys-only').should('not.exist');
    gcy('project-branch-merge-delete-branch-checkbox').should('not.exist');
    mergeSection.applyMerge();
    translationsView.visitWithBranch(projectId, 'feature');
    waitForGlobalLoading();
    translationsView.assertTranslationValue(
      'shared-update-key',
      'en',
      'Hotfix on main'
    );
    branchesSection.visit(projectId);
    branchesSection.assertBranchExists('feature');
  });

  it('disables the update of a branch that is up to date with main', () => {
    branchesSection.visit(projectId);
    branchesSection.createBranch('fresh');
    branchesSection.assertUpdateDisabled('fresh');
  });

  it('stays on the list when main has nothing new for the branch', () => {
    branchesSection.visit(projectId);
    branchesSection.createBranch('fresh');
    branchesSection.assertUpdateDisabled('fresh');
    translationsView.visitWithBranch(projectId, 'main');
    waitForGlobalLoading();
    translationsView.editTranslation('shared-update-key', 'en', 'Temporary');
    translationsView.editTranslation(
      'shared-update-key',
      'en',
      'Original base text'
    );

    branchesSection.visit(projectId);
    branchesSection.assertUpdateEnabled('fresh');
    mergeSection.initiateUpdateFromBranches('fresh');

    mergeSection.assertStayedOnBranchList();
    branchesSection.assertUpdateDisabled('fresh');
  });

  it('disables the update when the open preview has nothing left', () => {
    translationsView.visitWithBranch(projectId, 'main');
    waitForGlobalLoading();
    translationsView.editTranslation('shared-update-key', 'en', 'Temporary');
    branchesSection.visit(projectId);
    mergeSection.initiateUpdateFromBranches('feature');
    mergeSection.assertStats({ modifications: 1 });

    translationsView.visitWithBranch(projectId, 'main');
    waitForGlobalLoading();
    translationsView.editTranslation(
      'shared-update-key',
      'en',
      'Original base text'
    );
    branchesSection.visit(projectId);
    mergeSection.initiateUpdateFromBranches('feature');
    mergeSection.assertNothingToMerge();
    mergeSection.goBackToBranches();
    branchesSection.assertUpdateDisabled('feature');
    branchesSection.assertNoPendingAction('feature');
  });

  it('disables the merge of a branch with nothing to merge', () => {
    branchesSection.visit(projectId);
    branchesSection.createBranch('fresh');
    branchesSection.assertMergeDisabled('fresh');
  });

  it('stays on the list when the branch has nothing new to merge', () => {
    branchesSection.visit(projectId);
    branchesSection.createBranch('fresh');
    translationsView.visitWithBranch(projectId, 'fresh');
    waitForGlobalLoading();
    translationsView.editTranslation('shared-update-key', 'en', 'Temporary');
    translationsView.editTranslation(
      'shared-update-key',
      'en',
      'Original base text'
    );

    branchesSection.visit(projectId);
    branchesSection.assertMergeEnabled('fresh');
    mergeSection.initiateMergeFromBranches('fresh');

    mergeSection.assertStayedOnBranchList();
    branchesSection.assertMergeDisabled('fresh');
  });

  it('reopens the pending update instead of creating a second one', () => {
    translationsView.visitWithBranch(projectId, 'main');
    waitForGlobalLoading();
    translationsView.editTranslation(
      'shared-update-key',
      'en',
      'Hotfix on main'
    );
    branchesSection.visit(projectId);
    mergeSection.initiateUpdateFromBranches('feature');
    mergeSection.assertDetailVisible();
    cy.url().should('include', '/merge/');
    cy.url().then((firstUrl) => {
      branchesSection.visit(projectId);
      mergeSection.initiateUpdateFromBranches('feature');
      mergeSection.assertDetailVisible();
      cy.url().should('eq', firstUrl);
    });
  });
});
