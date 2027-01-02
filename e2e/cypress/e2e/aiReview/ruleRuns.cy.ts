import {
  aiReviewTestData,
  getProjectByNameFromTestData,
} from '../../common/apiCalls/testData/testData';
import { login } from '../../common/apiCalls/common';
import { gcy, gcyAdvanced } from '../../common/shared';
import { E2AiReviewRulesView } from '../../compounds/aiReview/E2AiReviewRulesView';
import { E2AiReviewRunDialog } from '../../compounds/aiReview/E2AiReviewRunDialog';

describe('AI review rule runs', () => {
  let projectId: number;
  const rulesView = new E2AiReviewRulesView();
  const runDialog = new E2AiReviewRunDialog();

  beforeEach(() => {
    aiReviewTestData.clean();
    aiReviewTestData.generateStandard().then((res) => {
      projectId = getProjectByNameFromTestData(
        res.body,
        'ai_review_project'
      )!.id;
    });
    login('test_username');
  });

  afterEach(() => {
    aiReviewTestData.clean();
  });

  it('saving a rule offers no run and points to the batch operation', () => {
    rulesView.visit(projectId);
    const dialog = rulesView.openEditDialog('UI rule');
    gcy('ai-review-rule-form-existing-info').should('be.visible');
    cy.intercept('GET', '**/ai-review-rules*').as('rulesRefresh');
    dialog.save();
    gcy('ai-review-rule-dialog').should('not.exist');
    cy.wait('@rulesRefresh');
    gcy('ai-review-run-dialog').should('not.exist');
  });

  it('Retry failed reviews brings the failed count to 0', () => {
    rulesView.visit(projectId);
    rulesView.clickRetryFailed('UI rule');
    runDialog.assertVariant('retry').start();
    gcyAdvanced(
      { value: 'ai-review-rule-counts', mode: 'ACTIVE', failed: '0' },
      { timeout: 60_000 }
    ).should('exist');
  });

  it('the retry link is hidden without the batch machine translate scope', () => {
    login('prompts_viewer_username');
    rulesView.visit(projectId);
    gcy('ai-review-rule-item').should('have.length', 2);
    gcy('ai-review-rule-retry-failed').should('not.exist');
  });
});
