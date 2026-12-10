import { translationsDisabled } from '../../common/apiCalls/testData/testData';
import { login } from '../../common/apiCalls/common';
import {
  openKeyEditDialog,
  saveKeyEditDialog,
  visitTranslations,
} from '../../common/translations';

describe('Key usage context', () => {
  beforeEach(() => {
    translationsDisabled.clean();
    translationsDisabled
      .generateStandard()
      .then((r) => r.body)
      .then(({ users, projects }) => {
        login(users[0].username);
        visitTranslations(projects[0].id);
      });
  });

  it('adds, keeps and removes a component the key is used in', () => {
    openAdvancedTab();
    cy.gcy('key-edit-usage-context-item').should('not.exist');
    cy.gcy('key-edit-usage-context-add').click();
    cy.gcy('key-edit-usage-context-component').type('CheckoutSummary');
    cy.gcy('key-edit-usage-context-description').type(
      'Order total box on the last checkout step'
    );
    save();

    openAdvancedTab();
    cy.gcy('key-edit-usage-context-component').should(
      'have.value',
      'CheckoutSummary'
    );
    cy.gcy('key-edit-usage-context-description').should(
      'have.value',
      'Order total box on the last checkout step'
    );
    cy.gcy('key-edit-usage-context-remove').click();
    save();

    openAdvancedTab();
    cy.gcy('key-edit-usage-context-add').should('be.visible');
    cy.gcy('key-edit-usage-context-item').should('not.exist');
  });

  it('requires a component name when a description is filled in', () => {
    openAdvancedTab();
    cy.gcy('key-edit-usage-context-add').click();
    cy.gcy('key-edit-usage-context-description').type('Orphan description');
    cy.gcy('translations-cell-main-action-button').should('be.disabled');
    cy.gcy('key-edit-usage-context-component').type('Header');
    cy.gcy('translations-cell-main-action-button').should('not.be.disabled');
  });

  function openAdvancedTab() {
    openKeyEditDialog('key');
    cy.gcy('key-edit-tab-advanced').click();
    cy.gcy('key-edit-usage-context').should('be.visible');
  }

  function save() {
    saveKeyEditDialog();
    cy.gcy('key-edit-usage-context').should('not.exist');
  }
});
