import { gcy, gcyAdvanced } from '../../common/shared';
import { waitForGlobalLoading } from '../../common/loading';

type PathStatus = 'FOUND' | 'NEW' | 'NO_LANGUAGE';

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

  shouldHavePathStatus(status: PathStatus) {
    gcyAdvanced({ value: 'git-connect-path-status', status }).should(
      'be.visible'
    );
    return this;
  }

  shouldNotAllowConnect() {
    gcy('git-connect-save').should('be.disabled');
    return this;
  }

  connect() {
    gcy('git-connect-save').should('not.be.disabled').click();
    waitForGlobalLoading();
    gcy('git-connect-dialog').should('not.exist');
  }
}
