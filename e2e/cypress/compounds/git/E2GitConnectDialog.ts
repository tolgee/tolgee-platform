import { gcy } from '../../common/shared';

export class E2GitConnectDialog {
  shouldOfferSchedules(count: number) {
    gcy('git-connect-schedule-select').click();
    gcy('git-connect-schedule-item').should('have.length', count);
    return this;
  }
}
