import { waitForGlobalLoading } from './loading';
import { confirmStandard, dismissMenu, gcyAdvanced } from './shared';

export function selectAll() {
  cy.gcy('translations-row-checkbox').first().click();
  cy.gcy('translations-select-all-button').first().click({ timeout: 20_000 });
  waitForGlobalLoading(500);
}

export function openBatchOperationMenu() {
  cy.gcy('batch-operations-select').click({ timeout: 20_000 });
}

export function findBatchOperation(operation: string) {
  return cy.gcy('batch-select-item').contains(operation);
}

export function selectOperation(operation: string) {
  openBatchOperationMenu();
  findBatchOperation(operation).click();
}

export function selectOperationById(id: string) {
  openBatchOperationMenu();
  gcyAdvanced({ value: 'batch-select-item', id }).click();
}

export function selectBatchLanguage(tag: string) {
  cy.gcy('batch-operations-section')
    .findDcy('translations-language-select-form-control')
    .click();
  gcyAdvanced({ value: 'translations-language-select-item', tag }).click();
  dismissMenu();
  cy.gcy('translations-language-select-item').should('not.exist');
}

export function executeBatchOperationWithConfirmation() {
  cy.gcy('batch-operations-submit-button').click();
  confirmStandard();
  cy.waitForDom();
  cy.gcy('batch-operation-dialog-ok', { timeout: 100_000 }).click();
}

export function executeBatchOperation() {
  cy.gcy('batch-operations-submit-button').click();
  cy.waitForDom();
  cy.gcy('batch-operation-dialog-ok', { timeout: 100_000 }).click();
}

export function deleteSelected() {
  selectOperationById('delete');
  executeBatchOperationWithConfirmation();
}
