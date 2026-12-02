import { visitProjectDeveloperContentDelivery } from '../../common/shared';
import { gitIntegrationTestData } from '../../common/apiCalls/testData/testData';
import { login, setProperty } from '../../common/apiCalls/common';
import { setFeature } from '../../common/features';
import { E2GitView } from '../../compounds/git/E2GitView';

describe('Git integration', () => {
  const view = new E2GitView();
  let projectId: number;

  beforeEach(() => {
    setFeature('GIT_INTEGRATION', true);
    setGitHubApp('e2e');
    gitIntegrationTestData.clean();
    gitIntegrationTestData.generateStandard().then((response) => {
      projectId = response.body.projects[0].id;
      login('test_username');
    });
  });

  afterEach(() => {
    gitIntegrationTestData.clean();
    setFeature('GIT_INTEGRATION', true);
    setGitHubApp(null);
  });

  it('opens from the developer settings', () => {
    visitProjectDeveloperContentDelivery(projectId);
    view.openFromDeveloperMenu();
  });

  it('shows a connected repository with its branch', () => {
    view.visit(projectId);
    view
      .repositoryCard('tolgee/app')
      .shouldExist()
      .shouldHaveBranch('main')
      .shouldHaveStatus('never')
      .shouldAllowPush();
    view.shouldOfferAnotherRepository();
  });

  it('disconnects a repository and shows the empty state', () => {
    view.visit(projectId);
    view.repositoryCard('tolgee/app').disconnect();
    view.shouldBeEmpty();
  });

  it('is read-only without the feature', () => {
    setFeature('GIT_INTEGRATION', false);
    view.visit(projectId);
    view.shouldShowDisabledFeature();
    view.repositoryCard('tolgee/app').shouldNotAllowPush();
  });

  it('says when GitHub is not set up on the server', () => {
    setGitHubApp(null);
    view.visit(projectId);
    view.shouldShowNotConfigured();
  });
});

function setGitHubApp(value: string | null) {
  ['appId', 'appSlug', 'privateKey', 'clientId', 'clientSecret'].forEach(
    (name) => setProperty(`git.github.${name}`, value)
  );
}
