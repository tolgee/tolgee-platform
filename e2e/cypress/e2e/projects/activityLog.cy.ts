import 'cypress-file-upload';
import { login } from '../../common/apiCalls/common';
import { putAutoTranslationsSettings } from '../../common/apiCalls/autoTranslationsSettings';
import { batchJobs } from '../../common/apiCalls/testData/testData';
import {
  deleteSelected,
  executeBatchOperation,
  selectAll,
  selectOperation,
} from '../../common/batchOperations';
import { createComment, resolveComment } from '../../common/comments';
import { importJson } from '../../common/import';
import { waitForGlobalLoading } from '../../common/loading';
import { confirmStandard, dismissMenu, gcy } from '../../common/shared';
import { setStateToReviewed } from '../../common/state';
import {
  createTranslation,
  editCell,
  editKeyName,
  visitTranslations,
} from '../../common/translations';
import { E2ActivityLog } from '../../compounds/E2ActivityLog';

// "a-key" with a translation in every language and key1 to key100 with an English one
const KEY_COUNT = 101;

describe('Activity log', { scrollBehavior: false }, () => {
  const log = new E2ActivityLog();
  let projectId: number;

  beforeEach(() => {
    batchJobs.clean();
    batchJobs.generateStandard().then((data) => {
      projectId = data.body.projects[0].id;
      login('test_username');
    });
  });

  afterEach(() => {
    batchJobs.clean();
  });

  it('shows an import of new keys', () => {
    importJson(projectId, { new1: 'one', new2: 'two', new3: 'three' });
    log
      .visit(projectId)
      .assertTitleContains('IMPORT', '3')
      .openDetail('IMPORT')
      .assertEntityCount('Key', 3)
      .assertEntityCount('Translation', 3)
      .assertField('Key', 'name', 'new1', 'new2', 'new3')
      .assertField('Translation', 'text', 'one', 'two', 'three');
  });

  it('shows an import that only changes translations', () => {
    importJson(
      projectId,
      { key1: 'imported1', key2: 'imported2' },
      { override: true }
    );
    log
      .visit(projectId)
      .openDetail('IMPORT')
      .assertEntityCount('Translation', 2)
      .assertField('Translation', 'text', 'imported1', 'imported2');
    gcy('activity-detail-dialog').should('not.contain', 'Imported 0');
  });

  it('shows auto translation', () => {
    putAutoTranslationsSettings(projectId, {
      usingTranslationMemory: false,
      usingMachineTranslation: true,
    });
    visitTranslations(projectId);
    createTranslation({ key: 'auto-key', translation: 'hello' });
    gcy('translation-text')
      .contains('hello translated with')
      .should('be.visible');
    log
      .visit(projectId)
      .openDetail('AUTO_TRANSLATE')
      .assertEntityCount('Translation', 2)
      .assertEntityContains('Translation', 'auto-key')
      .assertField('Translation', 'text', 'from en to de', 'from en to cs');
  });

  it('shows machine translation of more keys than one page, once', () => {
    machineTranslateAll();
    log
      .visit(projectId)
      .openDetail('BATCH_MACHINE_TRANSLATE')
      .assertEntityCount('Translation', KEY_COUNT)
      .assertField('Translation', 'text', 'from en to de');

    machineTranslateAll();
    log.visit(projectId);
    gcy('activity-compact')
      .filter('[data-cy-type="BATCH_MACHINE_TRANSLATE"]')
      .should('have.length', 1);
  });

  it('shows pre-translation from memory', () => {
    visitTranslations(projectId);
    selectAll();
    selectOperation('Translate from memory');
    executeBatchOperation();
    log
      .visit(projectId)
      .openDetail('BATCH_PRE_TRANSLATE_BY_TM')
      .assertField('Translation', 'text', 'de');
  });

  it('shows tagging and untagging', () => {
    changeTags('Add tags', 'Add');
    changeTags('Remove tags', 'new-tag');
    log
      .visit(projectId)
      .openDetail('BATCH_TAG_KEYS')
      .assertEntityCount('KeyMeta', KEY_COUNT)
      .assertEntityContains('KeyMeta', 'a-key')
      .assertField('KeyMeta', 'tags', 'new-tag');
    log
      .visit(projectId)
      .openDetail('BATCH_UNTAG_KEYS')
      .assertEntityCount('KeyMeta', KEY_COUNT)
      .assertField('KeyMeta', 'tags', 'new-tag');
  });

  it('shows copying, state change and clearing of translations', () => {
    visitTranslations(projectId);
    selectAll();
    selectOperation('Copy translations');
    gcy('batch-operation-copy-source-select').click();
    gcy('batch-operation-copy-source-select-item').contains('English').click();
    selectLanguage('German');
    executeBatchOperation();

    selectAll();
    selectOperation('Mark as reviewed');
    selectLanguage('English');
    executeBatchOperation();

    selectAll();
    selectOperation('Clear translations');
    selectLanguage('English');
    executeBatchOperation();

    log
      .visit(projectId)
      .openDetail('BATCH_COPY_TRANSLATIONS')
      .assertEntityCount('Translation', KEY_COUNT)
      .assertField('Translation', 'text', 'de', 'en');
    log
      .visit(projectId)
      .openDetail('BATCH_SET_TRANSLATION_STATE')
      .assertEntityCount('Translation', KEY_COUNT)
      .assertField('Translation', 'state', 'Translated', 'Reviewed');
    log
      .visit(projectId)
      .openDetail('BATCH_CLEAR_TRANSLATIONS')
      .assertEntityCount('Translation', KEY_COUNT)
      .assertField('Translation', 'text', 'en');
  });

  it('shows deletion of keys', () => {
    visitTranslations(projectId);
    selectAll();
    deleteSelected();
    log
      .visit(projectId)
      .openDetail('KEY_SOFT_DELETE')
      .assertEntityCount('Key', KEY_COUNT)
      .assertEntityContains('Key', 'a-key');
  });

  it('shows changes of a single key', () => {
    visitTranslations(projectId);
    createTranslation({ key: 'a-created-key', translation: 'first text' });
    editCell('first text', 'second text');
    setStateToReviewed('second text');
    createComment('my comment', 'a-created-key', 'en');
    resolveComment('my comment');
    editKeyName('a-created-key', 'a-renamed-key');

    log
      .visit(projectId)
      .openDetail('CREATE_KEY')
      .assertField('Key', 'name', 'a-created-key')
      .assertField('Translation', 'text', 'first text');
    log
      .visit(projectId)
      .openDetail('SET_TRANSLATIONS')
      .assertEntityCount('Translation', 1)
      .assertField('Translation', 'text', 'first', 'second');
    log
      .visit(projectId)
      .openDetail('SET_TRANSLATION_STATE')
      .assertField('Translation', 'state', 'Translated', 'Reviewed');
    log
      .visit(projectId)
      .openDetail('TRANSLATION_COMMENT_ADD')
      .assertField('TranslationComment', 'text', 'my comment');
    log
      .visit(projectId)
      .openDetail('TRANSLATION_COMMENT_SET_STATE')
      .assertEntityCount('TranslationComment', 1);
    log
      .visit(projectId)
      .openDetail('KEY_NAME_EDIT')
      .assertField('Key', 'name', 'a-created-key', 'a-renamed-key');
  });

  it('shows the key of added and deleted screenshots', () => {
    visitTranslations(projectId);
    gcy('translations-table-cell').first().focus();
    gcy('translations-row')
      .first()
      .findDcy('cell-key-screenshot-file-input')
      .attachFile('screenshots/test_1.png', { subjectType: 'input' });
    gcy('screenshot-thumbnail').should('have.length', 1);
    gcy('screenshot-thumbnail-delete').click({ force: true });
    confirmStandard();
    gcy('screenshot-thumbnail').should('not.exist');

    ['SCREENSHOT_ADD', 'SCREENSHOT_DELETE'].forEach((type) =>
      log
        .visit(projectId)
        .assertTitleContains(type, 'a-key')
        .openDetail(type)
        .assertEntityCount('Screenshot', 1)
        .assertEntityContains('Screenshot', 'a-key')
    );
  });

  function machineTranslateAll() {
    visitTranslations(projectId);
    selectAll();
    selectOperation('Machine translation');
    executeBatchOperation();
  }

  function changeTags(operation: string, option: string) {
    visitTranslations(projectId);
    selectAll();
    selectOperation(operation);
    gcy('tag-autocomplete-input').type('new-tag');
    gcy('tag-autocomplete-option').contains(option).click();
    executeBatchOperation();
  }

  function selectLanguage(language: string) {
    gcy('batch-operations-section')
      .findDcy('translations-language-select-form-control')
      .click();
    gcy('translations-language-select-item').contains(language).click();
    dismissMenu();
    waitForGlobalLoading();
  }
});
