import { login } from '../../common/apiCalls/common';
import { prompt } from '../../common/apiCalls/testData/testData';
import { HOST } from '../../common/constants';
import {
  assertMessage,
  confirmStandard,
  gcy,
  gcyAdvanced,
} from '../../common/shared';

describe('basic prompt', () => {
  beforeEach(() => {
    prompt.clean();
    prompt
      .generateStandard()
      .then((r) => r.body)
      .then((data) => {
        const organization = data.organizations.find(
          (org) => org.name === 'my organization'
        );
        const user = data.users.find((u) =>
          [u.username, u.name].includes('owner@organization.com')
        );
        login(user.username);
        visitLlmProviders(organization.slug);
      });
  });

  it('can create llm provider', () => {
    gcy('global-plus-button').click();
    gcyAdvanced({ value: 'llm-provider-form-text-field', name: 'name' }).type(
      'new-provider'
    );
    gcyAdvanced({ value: 'llm-provider-form-text-field', name: 'apiUrl' }).type(
      'https://test.com'
    );
    gcyAdvanced({ value: 'llm-provider-form-text-field', name: 'apiKey' }).type(
      'secret key'
    );
    gcyAdvanced({
      value: 'llm-provider-form-text-field',
      name: 'model',
    }).type('some model');
    gcy('llm-provider-form-priority-select').click();
    gcy('llm-provider-form-priority-select-item').contains('High').click();

    gcy('llm-provider-create-dialog-submit').click();
    gcy('llm-provider-item-name').should('contain', 'new-provider');
  });

  it('can create an Opper provider', () => {
    cy.intercept('POST', '**/llm-providers').as('create');
    gcy('global-plus-button').click();
    gcy('llm-provider-form-type-select').click();
    gcyAdvanced({
      value: 'llm-provider-form-type-select-item',
      type: 'OPPER',
    }).click();
    gcyAdvanced({ value: 'llm-provider-form-text-field', name: 'apiUrl' })
      .find('input')
      .should('have.value', 'https://api.opper.ai/v3/compat');
    gcyAdvanced({ value: 'llm-provider-form-text-field', name: 'name' }).type(
      'opper-provider'
    );
    gcyAdvanced({ value: 'llm-provider-form-text-field', name: 'model' }).type(
      'mistral/mistral-large-2512'
    );
    gcy('llm-provider-create-dialog-submit').click();
    gcyAdvanced({ value: 'llm-provider-form-text-field', name: 'apiKey' })
      .find('input')
      .should('have.attr', 'aria-invalid', 'true');
    gcyAdvanced({ value: 'llm-provider-form-text-field', name: 'apiKey' }).type(
      'secret key'
    );
    gcy('llm-provider-create-dialog-submit').click();
    cy.wait('@create').then(({ request }) => {
      expect(request.body.type).to.eq('OPPER');
      expect(request.body.apiUrl).to.eq('https://api.opper.ai/v3/compat');
    });
    gcy('llm-provider-item-name').should('contain', 'opper-provider');
  });

  it('can edit llm provider', () => {
    gcy('llm-provider-item-name').should('contain', 'organization-provider');
    gcyAdvanced({
      value: 'llm-provider-item-type',
      name: 'organization-provider',
    }).should('contain', 'OpenAI');
    gcy('llm-provider-item-name')
      .should('contain', 'organization-provider')
      .click();
    gcy('llm-provider-form-type-select').click();
    gcy('llm-provider-form-type-select-item').contains('Azure OpenAI').click();
    gcyAdvanced({ value: 'llm-provider-form-text-field', name: 'name' }).type(
      'custom-provider'
    );
    gcyAdvanced({ value: 'llm-provider-form-text-field', name: 'apiUrl' })
      .find('input')
      .clear()
      .type('https://test.com');
    gcyAdvanced({ value: 'llm-provider-form-text-field', name: 'apiKey' }).type(
      'secret key'
    );
    gcyAdvanced({
      value: 'llm-provider-form-text-field',
      name: 'deployment',
    }).type('mock');
    gcy('llm-provider-create-dialog-update').click();
    gcy('llm-provider-item-name').should('contain', 'custom-provider');
    gcyAdvanced({
      value: 'llm-provider-item-type',
      name: 'custom-provider',
    }).should('contain', 'Azure OpenAI');
  });

  it('does not reveal the stored api key when editing', () => {
    cy.intercept('PUT', '**/llm-providers/*').as('update');
    gcy('llm-provider-item-name')
      .should('contain', 'organization-provider')
      .click();
    gcyAdvanced({ value: 'llm-provider-form-text-field', name: 'apiKey' })
      .find('input')
      .should('have.value', '');
    gcyAdvanced({ value: 'llm-provider-form-text-field', name: 'name' })
      .find('input')
      .type('-renamed');
    gcyAdvanced({ value: 'llm-provider-form-text-field', name: 'model' })
      .find('input')
      .type('some-model');
    gcy('llm-provider-create-dialog-update').click();
    cy.wait('@update').then(({ request, response }) => {
      expect(request.body.apiKey).to.eq('');
      expect(response.body).not.to.have.property('apiKey');
      expect(response.body.apiKeySet).to.eq(true);
    });
    gcy('llm-provider-item-name').should(
      'contain',
      'organization-provider-renamed'
    );
  });

  it('requires the api key again when the type changes', () => {
    cy.intercept('PUT', '**/llm-providers/*').as('update');
    gcy('llm-provider-item-name')
      .should('contain', 'organization-provider')
      .click();
    gcy('llm-provider-form-type-select').click();
    gcyAdvanced({
      value: 'llm-provider-form-type-select-item',
      type: 'ANTHROPIC',
    }).click();
    gcyAdvanced({ value: 'llm-provider-form-text-field', name: 'name' })
      .find('input')
      .type('organization-provider');
    gcyAdvanced({ value: 'llm-provider-form-text-field', name: 'model' })
      .find('input')
      .type('some-model');
    gcy('llm-provider-create-dialog-update').click();
    gcyAdvanced({ value: 'llm-provider-form-text-field', name: 'apiKey' })
      .find('input')
      .should('have.attr', 'aria-invalid', 'true');
    gcyAdvanced({ value: 'llm-provider-form-text-field', name: 'apiKey' })
      .find('input')
      .type('new key');
    gcy('llm-provider-create-dialog-update').click();
    cy.wait('@update').its('request.body.apiKey').should('eq', 'new key');
  });

  it('can delete llm provider', () => {
    gcyAdvanced({
      value: 'llm-provider-item-menu',
      name: 'organization-provider',
    }).click();
    gcy('llm-provider-menu-item-delete').click();
    confirmStandard();
    assertMessage('Provider deleted');
    gcy('llm-provider-item-name').should('not.exist');
  });

  it('server providers visible', () => {
    gcy('llm-providers-server').click();
    gcy('llm-provider-item-name').should('contain', 'server-provider');
    gcyAdvanced({
      value: 'llm-provider-item-type',
      name: 'server-provider',
    }).should('have.text', 'OpenAI');
  });

  it('does not show pricing info when billing is disabled', () => {
    gcy('llm-providers-server').click();
    gcy('llm-provider-item-name').should('contain', 'server-provider');
    gcy('llm-provider-pricing-info').should('not.exist');
  });

  function visitLlmProviders(organizationSlug: string) {
    cy.visit(`${HOST}/organizations/${organizationSlug}/llm-providers`);
  }
});
