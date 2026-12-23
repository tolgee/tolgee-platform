import { gcy, gcyAdvanced, selectInProjectMenu } from '../common/shared';
import { HOST } from '../common/constants';

const WEBAPP_DETAIL_PAGE_SIZE = 40;

export class E2ActivityChecker {
  visitDashboard(projectId: number, branch?: string) {
    cy.visit(
      `${HOST}/projects/${projectId}${
        branch ? `/tree/${encodeURIComponent(branch)}` : ''
      }`
    );
    gcy('project-dashboard-activity-list').should('be.visible');
    return this;
  }

  assertActivityCount(type: string, count: number) {
    this.getActivity(type).should('have.length', count);
    return this;
  }

  assertImported(counts: { keys: number; translations: number }) {
    gcy('activity-detail-dialog')
      .findDcy('activity-title')
      .should('have.attr', 'data-cy-key-count', `${counts.keys}`)
      .and('have.attr', 'data-cy-translation-count', `${counts.translations}`);
    return this;
  }

  assertLatestContains(type: string, text: string) {
    this.getActivity(type).first().should('contain', text);
    return this;
  }

  openLatestDetail(type: string) {
    this.getActivity(type)
      .first()
      .findDcy('activity-row-toggle')
      .click({ force: true });
    gcy('activity-detail-dialog').should('be.visible');
    return this;
  }

  getActivity(type: string) {
    return gcyAdvanced({ value: 'activity-revision-row', type });
  }

  assertEntityCount(entityType: string, count: number) {
    this.scrollUntilLoaded(entityType, count);
    this.getDetailEntities(entityType).should('have.length', count);
    return this;
  }

  private scrollUntilLoaded(entityType: string, count: number) {
    for (
      let i = WEBAPP_DETAIL_PAGE_SIZE;
      i < count;
      i += WEBAPP_DETAIL_PAGE_SIZE
    ) {
      this.getDetailEntities(entityType)
        .should('have.length.at.least', i)
        .last()
        .scrollIntoView();
    }
  }

  assertEntityContains(entityType: string, text: string) {
    this.getDetailEntities(entityType).should('contain', text);
    return this;
  }

  private getDetailEntities(entityType: string) {
    return gcyAdvanced({ value: 'activity-detail-entity', type: entityType });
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

  assertStateChange(from: string, to: string) {
    gcy('activity-detail-dialog')
      .findDcy('activity-state')
      .should(($states) => {
        const states = $states
          .toArray()
          .map((state) => state.getAttribute('data-cy-state'));
        expect(states).to.not.be.empty;
        expect(states.length % 2).to.equal(0);
        const expected = states.map((_, i) => (i % 2 === 0 ? from : to));
        expect(states).to.deep.equal(expected);
      });
    return this;
  }

  openLatestActivity(type: string) {
    selectInProjectMenu('Project Dashboard');
    cy.waitForDom();
    this.getActivity(type).first().click();
    return this;
  }

  assertSystemActorInDetails({ startedByUser }: { startedByUser: boolean }) {
    gcy('activity-detail-dialog').within(() => {
      gcyAdvanced({
        value: 'activity-system-actor',
        'started-by': String(startedByUser),
      }).should('be.visible');
    });
    return this;
  }

  assertActivityDetails(expectedTexts: string[]) {
    gcy('activity-detail-dialog').within(() => {
      expectedTexts.forEach((text) => {
        cy.contains(text).should('be.visible');
      });
    });
    return this;
  }
}
