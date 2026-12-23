import { login } from '../../common/apiCalls/common';
import { branchTestData } from '../../common/apiCalls/testData/testData';
import { deleteSelected, selectAll } from '../../common/batchOperations';
import { importJson } from '../../common/import';
import { visitTranslations } from '../../common/translations';
import { E2ActivityLog } from '../../compounds/E2ActivityLog';

describe('Activity log of a branch', () => {
  const branch = 'feature-branch';
  const log = new E2ActivityLog();
  let projectId: number;

  beforeEach(() => {
    branchTestData.clean();
    branchTestData.generateStandard().then((data) => {
      projectId = data.body.projects.find(
        (p) => p.name === 'Project with branches'
      ).id;
      login('branch');
    });
  });

  afterEach(() => {
    branchTestData.clean();
  });

  it('shows an import and a deletion with their entities', () => {
    importJson(projectId, { new1: 'one', new2: 'two' }, { branch });
    visitTranslations(projectId, branch);
    selectAll();
    deleteSelected();

    log
      .visit(projectId, branch)
      .assertTitleContains('IMPORT', '2')
      .openDetail('IMPORT')
      .assertEntityCount('Key', 2)
      .assertField('Translation', 'text', 'one', 'two');
    log
      .visit(projectId, branch)
      .openDetail('KEY_SOFT_DELETE')
      .assertEntityCount('Key', 2)
      .assertEntityContains('Key', 'new1');
  });

  it('keeps the activity of each branch apart', () => {
    importJson(projectId, { 'branch-key': 'branch text' }, { branch });
    importJson(projectId, { 'main-key': 'main text' });

    log
      .visit(projectId)
      .openDetail('IMPORT')
      .assertEntityCount('Key', 1)
      .assertField('Key', 'name', 'main-key');
    log
      .visit(projectId, branch)
      .openDetail('IMPORT')
      .assertEntityCount('Key', 1)
      .assertField('Key', 'name', 'branch-key');
  });
});
