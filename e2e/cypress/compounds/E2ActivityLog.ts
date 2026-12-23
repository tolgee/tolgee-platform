import { HOST } from '../common/constants';
import { gcy, gcyAdvanced } from '../common/shared';

const DETAIL_PAGE_SIZE = 40;

export class E2ActivityLog {
  visit(projectId: number, branch?: string) {
    cy.visit(`${HOST}/projects/${projectId}${branch ? `/tree/${branch}` : ''}`);
    gcy('project-dashboard-activity-list').should('be.visible');
    return this;
  }

  getActivity(type: string) {
    return gcyAdvanced({ value: 'activity-compact', type }).first();
  }

  assertTitleContains(type: string, text: string) {
    this.getActivity(type).should('contain', text);
    return this;
  }

  openDetail(type: string) {
    this.getActivity(type)
      .findDcy('activity-compact-detail-button')
      .click({ force: true });
    gcy('activity-detail-dialog').should('be.visible');
    return this;
  }

  /** Scrolls through the detail until all the entities are loaded. */
  assertEntityCount(entityType: string, count: number) {
    const entities = () =>
      gcyAdvanced({ value: 'activity-detail-entity', type: entityType });
    for (let i = DETAIL_PAGE_SIZE; i < count; i += DETAIL_PAGE_SIZE) {
      entities().should('have.length.at.least', i).last().scrollIntoView();
    }
    entities().should('have.length', count);
    return this;
  }

  assertEntityContains(entityType: string, text: string) {
    gcyAdvanced({ value: 'activity-detail-entity', type: entityType }).should(
      'contain',
      text
    );
    return this;
  }

  assertField(entityType: string, field: string, ...texts: string[]) {
    texts.forEach((text) =>
      gcyAdvanced({
        value: 'activity-detail-field',
        type: entityType,
        field,
      }).should('contain', text)
    );
    return this;
  }
}
