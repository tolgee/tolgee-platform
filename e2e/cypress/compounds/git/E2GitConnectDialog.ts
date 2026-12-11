import { confirmStandard, gcy, gcyAdvanced } from '../../common/shared';
import { waitForGlobalLoading } from '../../common/loading';

type PathStatus = 'FOUND' | 'NEW' | 'NO_LANGUAGE';
import { E2GitLabTokenStep } from './E2GitLabTokenStep';

type GitPushMethod = 'PULL_REQUEST' | 'PULL_REQUEST_AUTO_MERGE' | 'COMMIT';

export class E2GitConnectDialog {
  shouldOfferSchedules(count: number) {
    gcy('git-connect-schedule-select').click();
    gcy('git-connect-schedule-item').should('have.length', count);
    return this;
  }

  selectRepository(repository: string) {
    gcy('git-connect-repository-select').click();
    gcyAdvanced({ value: 'git-connect-repository-item', repository }).click();
    return this;
  }

  /** Picks from the Repository list that is open already, as it is after another access token was added. */
  pickOfferedRepository(repository: string) {
    gcyAdvanced({ value: 'git-connect-repository-item', repository }).click();
    return this;
  }

  addAnotherAccessToken(): E2GitLabTokenStep {
    gcy('git-connect-add-token').click();
    return new E2GitLabTokenStep();
  }

  shouldNameAccessToken(name: string) {
    gcy('git-connect-token-info').should('contain', name);
    return this;
  }

  changeAccessToken(): E2GitLabTokenStep {
    gcy('git-connect-change-token').click();
    return new E2GitLabTokenStep();
  }

  shouldBeOpen() {
    gcy('git-connect-save').should('be.visible');
    return this;
  }

  shouldAskForRepositoryFirst() {
    gcy('git-connect-repository-select').should('be.visible');
    gcy('git-connect-branch-select').should('not.exist');
    gcy('git-connect-save').should('be.disabled');
    return this;
  }

  searchRepository(text: string, repository: string) {
    gcy('git-connect-repository-select').find('input').clear().type(text);
    gcy('git-connect-repository-item').should('have.length', 1);
    gcyAdvanced({ value: 'git-connect-repository-item', repository }).click();
    return this;
  }

  shouldShowWaitingForOwner() {
    gcy('git-connect-waiting').should('be.visible');
    return this;
  }

  back() {
    gcy('git-connect-back').click();
    gcy('git-connect-github-button').should('be.visible');
  }

  shouldOfferLocation(path: string) {
    gcy('git-connect-location-select').click();
    gcyAdvanced({ value: 'git-connect-location-item', path }).should(
      'be.visible'
    );
    return this;
  }

  /** Expects the list of locations to be open. */
  enterDifferentPath() {
    gcy('git-connect-location-other').click();
    return this;
  }

  shouldNotOfferLocations() {
    gcy('git-connect-path').should('be.visible');
    gcy('git-connect-location-select').should('not.exist');
    return this;
  }

  typePath(path: string) {
    gcy('git-connect-path').clear().type(path);
    return this;
  }

  pickSuggestion(path: string) {
    gcyAdvanced({ value: 'git-connect-path-suggestion', path }).click();
    return this;
  }

  shouldHavePath(path: string) {
    gcy('git-connect-path').should('have.value', path);
    return this;
  }

  shouldHaveFormat(format: string) {
    gcyAdvanced({ value: 'git-connect-format-select', format }).should('exist');
    return this;
  }

  /** Opens the list of formats, expects its groups and picks a format. */
  pickFormat(format: string, groups: number) {
    gcy('git-connect-format-select').click();
    gcy('git-connect-format-group').should('have.length', groups);
    gcyAdvanced({ value: 'git-connect-format-item', format }).click();
    return this;
  }

  shouldHaveFormatHelp() {
    gcy('git-connect-format-help').should('be.visible');
    return this;
  }

  shouldNotHaveFormatHelp() {
    gcy('git-connect-format-help').should('not.exist');
    return this;
  }

  shouldHavePathStatus(status: PathStatus) {
    gcyAdvanced({ value: 'git-connect-path-status', status }).should(
      'be.visible'
    );
    return this;
  }

  shouldNotCheckPath() {
    gcy('git-connect-path').should('be.visible');
    gcy('git-connect-path-status').should('not.exist');
    return this;
  }

  shouldNotAllowConnect() {
    gcy('git-connect-save').should('be.disabled');
    return this;
  }

  pickPushMethod(method: GitPushMethod) {
    gcy('git-push-method-select').click();
    gcyAdvanced({ value: 'git-push-method-item', method }).click();
    return this;
  }

  shouldHavePushMethod(method: GitPushMethod) {
    gcyAdvanced({ value: 'git-push-method-select', method }).should('exist');
    return this;
  }

  shouldWarnAboutProtectedBranch() {
    gcy('git-push-method-warning').should('be.visible');
    return this;
  }

  shouldNotWarnAboutProtectedBranch() {
    gcy('git-push-method-warning').should('not.exist');
    return this;
  }

  selectSchedule(schedule: 'QUIET' | 'HOURLY' | 'DAILY' | 'MANUAL') {
    gcy('git-connect-schedule-select').click();
    gcyAdvanced({ value: 'git-connect-schedule-item', schedule }).click();
    return this;
  }

  pushOnlyExistingKeys() {
    gcy('git-connect-keys-select').click();
    gcyAdvanced({ value: 'git-connect-keys-item', keys: 'EXISTING' }).click();
    return this;
  }

  shouldOfferKeysFilter() {
    gcy('git-connect-advanced-toggle').click();
    gcy('git-connect-keys-filter').findDcy('keys-filter-select').click();
    gcyAdvanced({ value: 'submenu-item', id: 'tags' }).should('be.visible');
    return this;
  }

  /** All languages are chosen at first, so "All languages" clears the choice. */
  chooseNoLanguages() {
    gcy('git-connect-advanced-toggle').click();
    gcy('git-connect-languages').findDcy('languages-filter-select').click();
    gcy('languages-filter-all').click();
    cy.get('body').type('{esc}');
    return this;
  }

  shouldNotOfferExistingKeys() {
    gcy('git-connect-keys-select').click();
    gcyAdvanced({ value: 'git-connect-keys-item', keys: 'EXISTING' }).should(
      'have.attr',
      'aria-disabled',
      'true'
    );
    return this;
  }

  shouldLockRepositoryAndBranch() {
    gcy('git-connect-repository-select').find('input').should('be.disabled');
    gcy('git-connect-branch-select').find('input').should('be.disabled');
    return this;
  }

  /** Connects the repository, or saves the edited one. */
  connect() {
    gcy('git-connect-save').should('not.be.disabled').click();
    waitForGlobalLoading();
    gcy('git-connect-dialog').should('not.exist');
  }

  disconnect() {
    gcy('git-disconnect-button').click();
    confirmStandard();
    waitForGlobalLoading();
    gcy('git-connect-dialog').should('not.exist');
  }
}
