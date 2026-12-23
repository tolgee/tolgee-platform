import { HOST } from '../common/constants';
import { waitForGlobalLoading } from '../common/loading';
import { E2ActivityChecker } from './E2ActivityChecker';
import { dismissMenu, gcy, gcyAdvanced } from '../common/shared';

export class E2ActivityStream extends E2ActivityChecker {
  visit(projectId: number, search = '') {
    cy.visit(`${HOST}/projects/${projectId}/activity${search}`);
    waitForGlobalLoading();
    return this;
  }

  expandWithButton(type: string) {
    this.getActivity(type).findDcy('activity-row-toggle').click();
    return this;
  }

  assertOnlyType(type: string) {
    gcy('activity-revision-row').should(($rows) => {
      const types = $rows.toArray().map((row) => row.dataset.cyType);
      expect([...new Set(types)]).to.deep.equal([type]);
    });
    return this;
  }

  assertEmpty() {
    gcy('activity-revision-row').should('not.exist');
    gcy('global-empty-state').should('be.visible');
    return this;
  }

  openActivityFilter() {
    gcy('activity-stream-filter-activity').click();
    return this;
  }

  openPersonFilter() {
    gcy('activity-stream-filter-user').click();
    return this;
  }

  openTimeFilter() {
    gcy('activity-stream-filter-time').click();
    return this;
  }

  openDashboardActivityFilter() {
    gcy('activity-mini-filter-button').click();
    gcy('activity-mini-filter-events').click();
    return this;
  }

  closeFilter() {
    dismissMenu();
    return this;
  }

  toggleAll() {
    return this.togglePreset('ALL');
  }

  toggleEveryoneExceptMe() {
    return this.togglePreset('EXCEPT_ME');
  }

  toggleGroup(group: string) {
    gcyAdvanced({ value: 'activity-filter-group', group }).click();
    return this;
  }

  expandGroupWithKeyboard(group: string) {
    gcyAdvanced({ value: 'activity-filter-group', group })
      .focus()
      .type('{rightArrow}');
    return this;
  }

  toggleOptionWithKeyboard(option: string) {
    gcyAdvanced({ value: 'activity-filter-option', option })
      .focus()
      .type('{enter}');
    return this;
  }

  toggleOption(option: string) {
    gcyAdvanced({ value: 'activity-filter-option', option }).click();
    return this;
  }

  chooseTime(preset: string) {
    gcyAdvanced({ value: 'activity-date-preset', preset }).click();
    return this;
  }

  private togglePreset(preset: string) {
    gcyAdvanced({ value: 'activity-filter-preset', preset }).click();
    return this;
  }
}
