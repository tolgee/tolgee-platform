import 'cypress-file-upload';
import { login } from '../../common/apiCalls/common';
import { putAutoTranslationsSettings } from '../../common/apiCalls/autoTranslationsSettings';
import { batchJobs } from '../../common/apiCalls/testData/testData';
import {
  deleteSelected,
  executeBatchOperation,
  selectAll,
  selectBatchLanguage,
  selectOperationById,
} from '../../common/batchOperations';
import { createComment, resolveComment } from '../../common/comments';
import { importJson } from '../../common/import';
import { confirmStandard, gcy } from '../../common/shared';
import { setStateToReviewed } from '../../common/state';
import {
  createTranslation,
  editCell,
  editKeyName,
  visitTranslations,
} from '../../common/translations';
import { E2ActivityChecker } from '../../compounds/E2ActivityChecker';

const GENERATED_KEY_COUNT = 101;

describe('Activity log', { scrollBehavior: false }, () => {
  const activity = new E2ActivityChecker();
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
    activity
      .visitDashboard(projectId)
      .assertLatestImported({ keys: 3, translations: 3 })
      .openLatestDetail('IMPORT')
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
    activity
      .visitDashboard(projectId)
      .assertLatestImported({ keys: 0, translations: 2 })
      .openLatestDetail('IMPORT')
      .assertEntityCount('Translation', 2)
      .assertField('Translation', 'text', 'imported1', 'imported2');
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
    activity
      .visitDashboard(projectId)
      .openLatestDetail('AUTO_TRANSLATE')
      .assertEntityCount('Translation', 2)
      .assertEntityContains('Translation', 'auto-key')
      .assertField('Translation', 'text', 'from en to de', 'from en to cs');
  });

  it('shows every key of a machine translation larger than one detail page', () => {
    machineTranslateAll();
    activity
      .visitDashboard(projectId)
      .openLatestDetail('BATCH_MACHINE_TRANSLATE')
      .assertEntityCount('Translation', GENERATED_KEY_COUNT)
      .assertField('Translation', 'text', 'from en to de');
  });

  it('does not log a repeated machine translation that changes nothing', () => {
    machineTranslateAll();
    machineTranslateAll();
    activity
      .visitDashboard(projectId)
      .assertActivityCount('BATCH_MACHINE_TRANSLATE', 1);
  });

  it('shows pre-translation from memory', () => {
    visitTranslations(projectId);
    selectAll();
    selectOperationById('pre_translate');
    executeBatchOperation();
    activity
      .visitDashboard(projectId)
      .openLatestDetail('BATCH_PRE_TRANSLATE_BY_TM')
      .assertField('Translation', 'text', 'de');
  });

  it('shows tagging and untagging', () => {
    batchAddTag('new-tag');
    batchRemoveTag('new-tag');
    activity
      .visitDashboard(projectId)
      .openLatestDetail('BATCH_TAG_KEYS')
      .assertEntityCount('KeyMeta', GENERATED_KEY_COUNT)
      .assertEntityContains('KeyMeta', 'a-key')
      .assertField('KeyMeta', 'tags', 'new-tag');
    activity
      .visitDashboard(projectId)
      .openLatestDetail('BATCH_UNTAG_KEYS')
      .assertEntityCount('KeyMeta', GENERATED_KEY_COUNT)
      .assertField('KeyMeta', 'tags', 'new-tag');
  });

  it('shows copying, state change and clearing of translations', () => {
    visitTranslations(projectId);
    selectAll();
    selectOperationById('copy_translations');
    gcy('batch-operation-copy-source-select').click();
    gcy('batch-operation-copy-source-select-item').contains('English').click();
    selectBatchLanguage('de');
    executeBatchOperation();

    selectAll();
    selectOperationById('mark_as_reviewed');
    selectBatchLanguage('en');
    executeBatchOperation();

    selectAll();
    selectOperationById('clear_translations');
    selectBatchLanguage('en');
    executeBatchOperation();

    activity
      .visitDashboard(projectId)
      .openLatestDetail('BATCH_COPY_TRANSLATIONS')
      .assertEntityCount('Translation', GENERATED_KEY_COUNT)
      .assertField('Translation', 'text', 'de', 'en');
    activity
      .visitDashboard(projectId)
      .openLatestDetail('BATCH_SET_TRANSLATION_STATE')
      .assertEntityCount('Translation', GENERATED_KEY_COUNT)
      .assertStateChange('TRANSLATED', 'REVIEWED');
    activity
      .visitDashboard(projectId)
      .openLatestDetail('BATCH_CLEAR_TRANSLATIONS')
      .assertEntityCount('Translation', GENERATED_KEY_COUNT)
      .assertField('Translation', 'text', 'en');
  });

  it('shows deletion of keys', () => {
    visitTranslations(projectId);
    selectAll();
    deleteSelected();
    activity
      .visitDashboard(projectId)
      .openLatestDetail('KEY_SOFT_DELETE')
      .assertEntityCount('Key', GENERATED_KEY_COUNT)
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

    activity
      .visitDashboard(projectId)
      .openLatestDetail('CREATE_KEY')
      .assertField('Key', 'name', 'a-created-key')
      .assertField('Translation', 'text', 'first text');
    activity
      .visitDashboard(projectId)
      .openLatestDetail('SET_TRANSLATIONS')
      .assertEntityCount('Translation', 1)
      .assertField('Translation', 'text', 'first', 'second');
    activity
      .visitDashboard(projectId)
      .openLatestDetail('SET_TRANSLATION_STATE')
      .assertStateChange('TRANSLATED', 'REVIEWED');
    activity
      .visitDashboard(projectId)
      .openLatestDetail('TRANSLATION_COMMENT_ADD')
      .assertField('TranslationComment', 'text', 'my comment');
    activity
      .visitDashboard(projectId)
      .openLatestDetail('TRANSLATION_COMMENT_SET_STATE')
      .assertEntityCount('TranslationComment', 1);
    activity
      .visitDashboard(projectId)
      .openLatestDetail('KEY_NAME_EDIT')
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
      activity
        .visitDashboard(projectId)
        .assertLatestContains(type, 'a-key')
        .openLatestDetail(type)
        .assertEntityCount('Screenshot', 1)
        .assertEntityContains('Screenshot', 'a-key')
    );
  });

  function machineTranslateAll() {
    visitTranslations(projectId);
    selectAll();
    selectOperationById('machine_translate');
    executeBatchOperation();
  }

  function batchAddTag(tag: string) {
    changeTag('add_tags', tag);
  }

  function batchRemoveTag(tag: string) {
    changeTag('remove_tags', tag);
  }

  function changeTag(operationId: string, tag: string) {
    visitTranslations(projectId);
    selectAll();
    selectOperationById(operationId);
    gcy('tag-autocomplete-input').type(tag);
    gcy('tag-autocomplete-option').should('have.length', 1).click();
    executeBatchOperation();
  }
});
