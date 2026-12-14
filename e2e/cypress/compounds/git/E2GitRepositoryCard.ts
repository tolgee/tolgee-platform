import { confirmStandard, gcy, gcyAdvanced } from '../../common/shared';

import { E2GitBranchDialog } from './E2GitBranchDialog';
import { E2GitConnectDialog } from './E2GitConnectDialog';
import { E2GitPreviewDialog } from './E2GitPreviewDialog';
import { E2GitLabTokenStep } from './E2GitLabTokenStep';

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

  shouldNotHaveBranch(branch: string) {
    this.root
      .findDcyAdvanced({ value: 'git-branch-row', branch })
      .should('not.exist');
    return this;
  }

  /** Expects the row of a Git branch to say which Tolgee branch goes there. */
  shouldPushTolgeeBranch(tolgeeBranch: string, gitBranch: string) {
    this.row(gitBranch)
      .findDcyAdvanced({ value: 'git-tolgee-branch', name: tolgeeBranch })
      .should('be.visible');
    return this;
  }

  shouldNotOfferBranches() {
    this.root.findDcy('git-tolgee-branch').should('not.exist');
    this.root.findDcy('git-add-branch-button').should('not.exist');
    this.root.findDcy('git-branch-menu-button').should('not.exist');
    return this;
  }

  shouldNotOfferAddBranch() {
    this.root.findDcy('git-add-branch-button').should('not.exist');
    return this;
  }

  openAddBranch(): E2GitBranchDialog {
    this.root.findDcy('git-add-branch-button').click();
    return new E2GitBranchDialog();
  }

  configureBranch(gitBranch: string): E2GitBranchDialog {
    this.row(gitBranch).findDcy('git-branch-menu-button').click();
    gcy('git-branch-menu-configure').click();
    return new E2GitBranchDialog();
  }

  disconnectBranch(gitBranch: string) {
    this.row(gitBranch).findDcy('git-branch-menu-button').click();
    gcy('git-branch-menu-disconnect').click();
    confirmStandard();
    return this;
  }

  private row(gitBranch: string) {
    return this.root.findDcyAdvanced({
      value: 'git-branch-row',
      branch: gitBranch,
    });
  }

  shouldHaveStatus(status: string) {
    this.root
      .findDcyAdvanced({ value: 'git-branch-status', status })
      .should('be.visible');
    return this;
  }

  /** The row of a pull request that merges by itself says what it waits for. */
  shouldWaitForAutoMerge() {
    this.root
      .findDcyAdvanced({
        value: 'git-auto-merge-note',
        blocker: 'CHECKS_RUNNING',
      })
      .should('be.visible');
    return this;
  }

  shouldLinkCommit() {
    this.root.findDcy('git-commit-link').should('be.visible');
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

  /** A GitLab repository is reached with an access token, so a new token is what brings access back. */
  changeToken(): E2GitLabTokenStep {
    this.root.findDcy('git-reconnect-button').should('not.exist');
    this.root.findDcy('git-change-token-button').click();
    return new E2GitLabTokenStep();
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

  clickRefresh() {
    this.root.findDcy('git-refresh-button').click();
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

  shouldNotOfferPush() {
    this.root.findDcy('git-push-button').should('not.exist');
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
