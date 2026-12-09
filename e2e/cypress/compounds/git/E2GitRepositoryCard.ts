import { gcyAdvanced } from '../../common/shared';

import { E2GitConnectDialog } from './E2GitConnectDialog';
import { E2GitPreviewDialog } from './E2GitPreviewDialog';

export class E2GitRepositoryCard {
  constructor(private name: string) {}

  get root() {
    return gcyAdvanced({ value: 'git-repository-card', name: this.name });
  }

  shouldExist() {
    this.root.should('be.visible');
    return this;
  }

  shouldNotExist() {
    this.root.should('not.exist');
    return this;
  }

  shouldHaveBranch(branch: string) {
    this.root
      .findDcyAdvanced({ value: 'git-branch-row', branch })
      .should('be.visible');
    return this;
  }

  shouldHaveStatus(status: string) {
    this.root
      .findDcyAdvanced({ value: 'git-branch-status', status })
      .should('be.visible');
    return this;
  }

  shouldHaveSchedule(schedule: string) {
    this.root
      .findDcyAdvanced({ value: 'git-schedule-badge', schedule })
      .should('be.visible');
    return this;
  }

  shouldAllowPush() {
    this.root.findDcy('git-push-button').should('be.enabled');
    return this;
  }

  shouldNotAllowPush() {
    this.root.findDcy('git-push-button').should('be.disabled');
    return this;
  }

  shouldOfferReconnect() {
    this.root.findDcy('git-reconnect-button').should('be.visible');
    return this;
  }

  openPreview(): E2GitPreviewDialog {
    this.root.findDcy('git-preview-button').click();
    return new E2GitPreviewDialog();
  }

  shouldHavePullRequestChanges(changes: number) {
    this.root
      .findDcyAdvanced({ value: 'git-branch-status', changes: String(changes) })
      .should('be.visible');
    return this;
  }

  clickPush() {
    this.root.findDcy('git-push-button').click();
    return this;
  }

  /**
   * Answers the push in the browser. The fake provider of the E2E backend does not know the pull
   * requests of the test data, so a real push of an approved or paused branch would fail.
   */
  stubPush(answeredState: 'APPROVED' | 'PAUSED') {
    cy.intercept('POST', '**/branches/*/push*', {
      statusCode: 200,
      body: {
        id: 1,
        gitBranch: 'main',
        pullRequestNumber: 2,
        pullRequestState: answeredState,
        pullRequestChanges: 8,
        hasPendingChanges: false,
      },
    }).as('gitPush');
    return this;
  }

  shouldNotHavePushed() {
    cy.get('@gitPush.all').should('have.length', 0);
    return this;
  }

  shouldHavePushedConfirming(confirmed: 'APPROVED' | 'REPLACE_COMMITS') {
    cy.wait('@gitPush')
      .its('request.url')
      .should('contain', `confirmed=${confirmed}`);
    return this;
  }

  shouldLinkPullRequest(number: number) {
    this.root
      .findDcyAdvanced({
        value: 'git-pull-request-link',
        number: String(number),
      })
      .should('be.visible');
    return this;
  }

  shouldNotOfferPreview() {
    this.root.findDcy('git-preview-button').should('not.exist');
    return this;
  }

  openEdit(): E2GitConnectDialog {
    this.root.findDcy('git-edit-button').click();
    return new E2GitConnectDialog();
  }

  disconnect() {
    this.openEdit().disconnect();
  }
}
