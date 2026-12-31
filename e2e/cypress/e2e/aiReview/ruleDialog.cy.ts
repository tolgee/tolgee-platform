import {
  aiReviewTestData,
  getProjectByNameFromTestData,
} from '../../common/apiCalls/testData/testData';
import { login } from '../../common/apiCalls/common';
import { gcy, gcyAdvanced } from '../../common/shared';
import { waitForGlobalLoading } from '../../common/loading';
import { E2AiReviewRulesView } from '../../compounds/aiReview/E2AiReviewRulesView';

describe('AI review rule dialog', () => {
  let projectId: number;
  let branchingProjectId: number;
  const rulesView = new E2AiReviewRulesView();

  beforeEach(() => {
    aiReviewTestData.clean();
    aiReviewTestData.generateStandard().then((res) => {
      projectId = getProjectByNameFromTestData(
        res.body,
        'ai_review_project'
      )!.id;
      branchingProjectId = getProjectByNameFromTestData(
        res.body,
        'ai_review_branching_project'
      )!.id;
    });
    login('test_username');
  });

  afterEach(() => {
    aiReviewTestData.clean();
  });

  function openCreateDialog(id: number) {
    rulesView.visit(id);
    return rulesView.openCreateDialog();
  }

  it('creates a rule with tags, languages, branches and a custom threshold', () => {
    const dialog = openCreateDialog(branchingProjectId);
    dialog.getNameInput().type('Branch rule');

    gcy('ai-review-rule-form-keys-filter')
      .findDcy('keys-filter-select')
      .click();
    gcyAdvanced({ value: 'submenu-item', id: 'tags' }).click();
    gcy('filter-item').contains('ui').click();
    cy.get('body').type('{esc}');
    cy.get('body').type('{esc}');

    gcy('ai-review-rule-form-languages')
      .findDcy('languages-filter-select')
      .click();
    gcyAdvanced({
      value: 'translations-language-select-item',
      tag: 'de',
    }).click();
    cy.get('body').type('{esc}');

    gcy('ai-review-rule-form-branch-in').type('release{enter}');
    gcy('ai-review-rule-form-branch-not-in').type('feature/*{enter}');

    dialog.selectActiveMode();
    dialog.setThreshold(90);

    dialog.save();
    waitForGlobalLoading();

    rulesView.getRule('Branch rule').within(() => {
      gcy('ai-review-rule-language-flag').should('have.length', 1);
      // Two or more filters are shown as a count; the tooltip lists them.
      gcy('ai-review-rule-filters-count')
        .should('contain', '3 filters')
        .trigger('mouseover');
    });
    gcy('ai-review-rule-filters-tooltip').within(() => {
      gcyAdvanced({
        value: 'ai-review-scope-chip',
        scope: 'ui',
        kind: 'include',
      }).should('exist');
      gcyAdvanced({
        value: 'ai-review-scope-chip',
        scope: 'release',
        kind: 'include',
      }).should('exist');
      gcyAdvanced({
        value: 'ai-review-scope-chip',
        scope: 'feature/*',
        kind: 'exclude',
      }).should('exist');
    });

    rulesView
      .openEditDialog('Branch rule')
      .getThresholdInput()
      .should('have.value', '90');
  });

  it('selecting a branch removes it from the except options', () => {
    const dialog = openCreateDialog(branchingProjectId);
    gcy('ai-review-rule-form-branch-in').type('main{enter}');
    gcy('ai-review-rule-form-branch-not-in').click();
    dialog.getScopeOption('release').should('be.visible');
    dialog.getScopeOption('main').should('not.exist');
  });

  it('the score-only rule keeps both modes and shows no threshold', () => {
    rulesView.visit(projectId);
    const dialog = rulesView.openEditDialog('Legal score only');
    gcy('ai-review-rule-form-mode-score-only')
      .find('input')
      .should('be.checked')
      .and('not.be.disabled');
    gcy('ai-review-rule-form-threshold-slider').should('not.exist');
    dialog.selectActiveMode();
    gcy('ai-review-rule-form-threshold-slider').should('be.visible');
    dialog.selectScoreOnlyMode();
    gcy('ai-review-rule-form-threshold-slider').should('not.exist');
    dialog.save();
    waitForGlobalLoading();
    rulesView.getRule('Legal score only').within(() => {
      rulesView.getRuleMode('SCORE_ONLY').should('exist');
    });
  });

  it('a new rule cannot be score only while another rule is', () => {
    openCreateDialog(projectId);
    gcy('ai-review-rule-form-mode-active').find('input').should('be.checked');
    gcy('ai-review-rule-form-mode-score-only')
      .find('input')
      .should('be.disabled');
    gcy('ai-review-rule-form-threshold-slider').should('be.visible');
    gcy('ai-review-rule-form-score-only-priority-warning').should('be.visible');
    gcy('ai-review-rule-form-mode-score-only-wrapper').trigger('mouseover');
    gcy('ai-review-rule-form-score-only-taken-hint').should('be.visible');
  });

  it('a disabled score-only rule blocks the option but shows no warning', () => {
    rulesView.visit(projectId);
    rulesView.toggleRule('Legal score only');
    waitForGlobalLoading();
    rulesView.openCreateDialog();
    gcy('ai-review-rule-form-mode-score-only')
      .find('input')
      .should('be.disabled');
    gcy('ai-review-rule-form-score-only-priority-warning').should('not.exist');
  });

  it('editing one of two old score-only rules keeps it score only', () => {
    cy.intercept('GET', '**/ai-review-rules*', (req) =>
      req.continue((res) => {
        res.body._embedded.aiReviewRules
          .filter((rule) => rule.name === 'UI rule')
          .forEach((rule) => {
            rule.never = false;
            rule.mode = 'SCORE_ONLY';
          });
      })
    );
    rulesView.visit(projectId);
    rulesView.openEditDialog('UI rule');
    gcy('ai-review-rule-form-mode-score-only')
      .find('input')
      .should('be.checked')
      .and('not.be.disabled');
  });

  it('a Never rule does not take the score-only slot', () => {
    const dialog = openCreateDialog(branchingProjectId);
    dialog.getNameInput().type('Never rule');
    gcy('ai-review-rule-form-never').click();
    dialog.save();
    waitForGlobalLoading();
    rulesView.getRule('Never rule').should('exist');
    rulesView.openCreateDialog();
    gcy('ai-review-rule-form-mode-score-only')
      .find('input')
      .should('be.checked')
      .and('not.be.disabled');
  });

  it('a project without a score-only rule starts a new rule as score only', () => {
    openCreateDialog(branchingProjectId);
    gcy('ai-review-rule-form-mode-score-only')
      .find('input')
      .should('be.checked')
      .and('not.be.disabled');
    gcy('ai-review-rule-form-score-only-priority-warning').should('not.exist');
  });

  it('Never hides prompt, mode, threshold and QA and shows the info', () => {
    openCreateDialog(branchingProjectId);
    gcy('ai-review-rule-form-mode').should('be.visible');
    gcy('ai-review-rule-form-never').click();
    gcy('ai-review-rule-form-never-info').should('be.visible');
    gcy('ai-review-rule-form-mode').should('not.exist');
    gcy('ai-review-rule-form-prompt').should('not.exist');
    gcy('ai-review-rule-form-threshold-slider').should('not.exist');
    gcy('ai-review-rule-form-skip-qa').should('not.exist');
  });

  it('Save needs a name and at least one language', () => {
    const dialog = openCreateDialog(projectId);
    dialog.getSaveButton().should('be.disabled');
    dialog.getNameInput().type('Named');
    dialog.getSaveButton().should('not.be.disabled');
    gcy('ai-review-rule-form-languages')
      .findDcy('languages-filter-select')
      .click();
    gcy('languages-filter-all').click();
    cy.get('body').type('{esc}');
    dialog.getSaveButton().should('be.disabled');
  });

  it('branch fields are hidden when branching is off', () => {
    openCreateDialog(projectId);
    gcy('ai-review-rule-form-keys-filter')
      .findDcy('keys-filter-select')
      .should('exist');
    gcy('ai-review-rule-form-branch-in').should('not.exist');
    gcy('ai-review-rule-form-branch-not-in').should('not.exist');
  });

  it('QA checkbox is hidden when QA is off', () => {
    openCreateDialog(projectId);
    gcy('ai-review-rule-form-prompt').should('be.visible');
    gcy('ai-review-rule-form-skip-qa').should('not.exist');
  });

  it('edit keeps values', () => {
    rulesView.visit(projectId);
    const dialog = rulesView.openEditDialog('UI rule');
    dialog.getNameInput().should('have.value', 'UI rule');
    gcy('ai-review-rule-form-mode-active').find('input').should('be.checked');
    dialog.getThresholdInput().should('have.value', '85');
    dialog.save();
    waitForGlobalLoading();
    rulesView.getRule('UI rule').should('exist');
  });
});
