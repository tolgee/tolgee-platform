import {
  getProjectByNameFromTestData,
  qaTestData,
} from '../../common/apiCalls/testData/testData';
import { login } from '../../common/apiCalls/common';
import { gcyAdvanced } from '../../common/shared';
import {
  executeBatchOperation,
  openBatchOperationMenu,
  selectAll,
} from '../../common/batchOperations';
import { E2TranslationsView } from '../../compounds/E2TranslationsView';

describe('QA recheck batch operation', () => {
  beforeEach(() => {
    qaTestData.clean();
    qaTestData.generateStandard().then((res) => {
      login('test_username');
      new E2TranslationsView().visit(
        getProjectByNameFromTestData(res.body, 'test_project')!.id
      );
    });
  });

  afterEach(() => {
    qaTestData.clean();
  });

  it('can be started without a server admin role', () => {
    selectAll();
    openBatchOperationMenu();
    gcyAdvanced({ value: 'batch-select-item', id: 'qa_recheck' }).click();
    executeBatchOperation();
  });
});
