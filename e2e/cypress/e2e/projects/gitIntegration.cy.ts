import {
  confirmStandard,
  gcy,
  visitProjectDeveloperContentDelivery,
} from '../../common/shared';
import {
  gitIntegrationBranchesTestData,
  gitIntegrationGitLabTestData,
  gitIntegrationPullRequestStatesTestData,
  gitIntegrationStatesTestData,
  gitIntegrationTestData,
} from '../../common/apiCalls/testData/testData';
import { login, setProperty, v2apiFetch } from '../../common/apiCalls/common';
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

  it('shows no branch controls in a project without branching', () => {
    view.visit(projectId);
    view.repositoryCard('tolgee/app').shouldExist().shouldNotOfferBranches();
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

  it('offers the push rhythm when connecting', () => {
    view.visit(projectId);
    view
      .openConnectAnotherDialog()
      .selectRepository('tolgee/app')
      .shouldOfferSchedules(4);
  });

  it('connects the translation files it found', () => {
    view.visit(projectId);
    view.repositoryCard('tolgee/app').disconnect();
    view
      .openConnectDialog()
      .selectRepository('tolgee/app')
      .shouldHavePathStatus('FOUND')
      .connect();
    view.repositoryCard('tolgee/app').shouldExist().shouldHaveBranch('main');
  });

  it('checks a path that is typed in', () => {
    view.visit(projectId);
    view
      .openConnectAnotherDialog()
      .selectRepository('tolgee/app')
      .shouldOfferLocation('i18n/en.json')
      .enterDifferentPath()
      .typePath('locales/')
      .shouldHavePathStatus('NEW')
      .typePath('i18n/all.json')
      .shouldHavePathStatus('NO_LANGUAGE')
      .shouldNotAllowConnect()
      .typePath('i1')
      .pickSuggestion('i18n/')
      .pickSuggestion('i18n/en.json')
      .shouldHavePath('i18n/en.json')
      .shouldHavePathStatus('FOUND');
  });

  it('connects a repository without translation files', () => {
    view.visit(projectId);
    view
      .openConnectAnotherDialog()
      .selectRepository('tolgee/web')
      .shouldNotOfferLocations()
      .shouldHavePath('i18n/en.json')
      .shouldHavePathStatus('NEW')
      .connect();
    view.repositoryCard('tolgee/web').shouldExist().shouldHaveBranch('main');
  });

  it('takes the format from the extension of a typed path', () => {
    view.visit(projectId);
    view
      .openConnectAnotherDialog()
      .selectRepository('tolgee/web')
      .shouldHaveFormat('generic_structured_json')
      .typePath('lib/l10n/app_en.arb')
      .shouldHaveFormat('flutter_arb')
      .shouldHavePathStatus('NEW')
      .connect();
    view.repositoryCard('tolgee/web').shouldExist().shouldHaveBranch('main');
  });

  it('offers the formats in the groups of the Export page', () => {
    view.visit(projectId);
    view
      .openConnectAnotherDialog()
      .selectRepository('tolgee/web')
      .pickFormat('apple_xcstrings', 7)
      .shouldHaveFormat('apple_xcstrings');
  });

  it('connects Android resources by a typed path', () => {
    view.visit(projectId);
    view
      .openConnectAnotherDialog()
      .selectRepository('tolgee/web')
      .shouldNotHaveFormatHelp()
      .typePath('app/src/main/res/values/strings.xml')
      .shouldHaveFormat('android_xml')
      .shouldHaveFormatHelp()
      .shouldHavePathStatus('NEW')
      .typePath('shared/composeResources/values/strings.xml')
      .shouldHaveFormat('android_xml')
      .typePath('i18n/en.json')
      .shouldHaveFormat('generic_structured_json')
      .typePath('shared/composeResources/values/strings.xml')
      .shouldHaveFormat('compose_xml')
      .shouldHavePathStatus('NEW')
      .connect();
    view.repositoryCard('tolgee/web').shouldExist().shouldHaveBranch('main');
  });

  it('connects Apple strings by a typed path', () => {
    view.visit(projectId);
    view
      .openConnectAnotherDialog()
      .selectRepository('tolgee/web')
      .typePath('ios/App/en.lproj/Localizable.stringsdict')
      .shouldHaveFormat('apple_strings')
      .shouldHavePathStatus('NEW')
      .connect();
    view.repositoryCard('tolgee/web').shouldExist().shouldHaveBranch('main');
  });

  it('connects a String Catalog, whose path has no language', () => {
    view.visit(projectId);
    view
      .openConnectAnotherDialog()
      .selectRepository('tolgee/web')
      .typePath('App/Localizable.xcstrings')
      .shouldHaveFormat('apple_xcstrings')
      .shouldHavePathStatus('NEW')
      .connect();
    view.repositoryCard('tolgee/web').shouldExist().shouldHaveBranch('main');
  });

  it('starts connecting with the provider choice', () => {
    view.visit(projectId);
    const form = view
      .openProviders()
      .shouldOfferGitHubAsInstalled()
      .shouldShowComingProviders(2)
      .chooseGitHub();
    form.shouldAskForRepositoryFirst().back();
  });

  it('shows the rest of the form once a repository is chosen', () => {
    view.visit(projectId);
    view
      .openConnectAnotherDialog()
      .shouldAskForRepositoryFirst()
      .selectRepository('tolgee/app')
      .shouldHavePathStatus('FOUND');
  });

  it('finds a repository by typing', () => {
    view.visit(projectId);
    view
      .openConnectAnotherDialog()
      .searchRepository('web', 'tolgee/web')
      .shouldHavePath('i18n/en.json')
      .shouldHavePathStatus('NEW');
  });

  it('connects the same repository again for other files', () => {
    view.visit(projectId);
    view
      .openConnectAnotherDialog()
      .selectRepository('tolgee/app')
      .shouldOfferLocation('i18n/en.json')
      .enterDifferentPath()
      .typePath('emails/')
      .shouldHavePathStatus('NEW')
      .connect();
    view.shouldHaveRepositoryCards('tolgee/app', 2);
  });

  it('offers the install page only after a return from GitHub without a repository', () => {
    view.stubNoGitHubRepositories();
    view.visit(projectId);
    view.openProviders().shouldNotOfferInstall();
    view
      .visitAfterGitHubReturn(projectId)
      .shouldOfferInstall()
      .shouldSendToInstallPage();
  });

  it('goes on to the install page once when signing in brings no repository', () => {
    view.stubNoGitHubRepositories().stubGitHubReturns();
    view.visit(projectId);
    view.openProviders().signInOnGitHub().shouldOfferInstall();
    view.shouldHaveGoneToInstallPage(1);
  });

  it('says that an owner on GitHub has to approve the app', () => {
    v2apiFetch(
      `projects/${projectId}/git-integration/github/installation-request`,
      { method: 'POST' }
    );
    view.visit(projectId);
    view.openConnectAnotherDialog().shouldShowWaitingForOwner().back();
  });

  it('edits the rhythm of a repository', () => {
    view.visit(projectId);
    const card = view.repositoryCard('tolgee/app');
    card
      .openEdit()
      .shouldLockRepositoryAndBranch()
      .shouldHavePath('i18n/en.json')
      .shouldNotCheckPath()
      .selectSchedule('HOURLY')
      .connect();
    card.shouldHaveSchedule('HOURLY');
  });

  it('commits to a branch without a pull request', () => {
    stubGitBranches(['main']);
    view.visit(projectId);
    view
      .openConnectAnotherDialog()
      .selectRepository('tolgee/web')
      .shouldHavePushMethod('PULL_REQUEST')
      .pickPushMethod('COMMIT')
      .shouldNotWarnAboutProtectedBranch()
      .connect();
    const card = view.repositoryCard('tolgee/web');
    card.shouldHaveStatus('never').clickPush();
    card.shouldHaveStatus('up-to-date').shouldLinkCommit();
  });

  it('opens a pull request that merges by itself', () => {
    view.visit(projectId);
    const card = view.repositoryCard('tolgee/app');
    card.openEdit().pickPushMethod('PULL_REQUEST_AUTO_MERGE').connect();
    card.clickPush();
    // It is not merged in the first minutes after a push, so that its checks can start.
    card.shouldHaveStatus('pull-request').shouldWaitForAutoMerge();
    card.openEdit().shouldHavePushMethod('PULL_REQUEST_AUTO_MERGE');
  });

  it('warns about commits to a protected branch', () => {
    stubGitBranches(['main'], ['main']);
    view.visit(projectId);
    view
      .openConnectAnotherDialog()
      .selectRepository('tolgee/web')
      .pickPushMethod('COMMIT')
      .shouldWarnAboutProtectedBranch();
  });

  it('switches a repository to commits in its settings', () => {
    view.visit(projectId);
    const card = view.repositoryCard('tolgee/app');
    card.openEdit().pickPushMethod('COMMIT').connect();
    card.openEdit().shouldHavePushMethod('COMMIT');
  });

  it('offers a filter of keys by their tags', () => {
    view.visit(projectId);
    view.repositoryCard('tolgee/app').openEdit().shouldOfferKeysFilter();
  });

  it('needs at least one language', () => {
    view.visit(projectId);
    view
      .repositoryCard('tolgee/app')
      .openEdit()
      .chooseNoLanguages()
      .shouldNotAllowConnect();
  });

  it('edits the path of a repository', () => {
    view.visit(projectId);
    const card = view.repositoryCard('tolgee/app');
    card.openEdit().typePath('locales/').shouldHavePathStatus('NEW').connect();
    card.openEdit().shouldHavePath('locales/en.json');
  });

  it('does not offer existing keys for a path without files', () => {
    view.visit(projectId);
    view
      .repositoryCard('tolgee/app')
      .openEdit()
      .typePath('locales/')
      .shouldHavePathStatus('NEW')
      .shouldNotOfferExistingKeys();
  });

  it('says in the preview that only existing keys are pushed', () => {
    view.visit(projectId);
    const card = view.repositoryCard('tolgee/app');
    card.openEdit().pushOnlyExistingKeys().connect();
    card.openPreview().shouldSayOnlyExistingKeys();
  });

  it('shows the rhythm on the card', () => {
    view.visit(projectId);
    view.repositoryCard('tolgee/app').shouldHaveSchedule('MANUAL');
  });

  it('is read-only without the feature', () => {
    setFeature('GIT_INTEGRATION', false);
    view.visit(projectId);
    view.shouldShowDisabledFeature();
    view.repositoryCard('tolgee/app').shouldNotAllowPush();
  });

  it('shows GitHub as not set up on a server without the GitHub App', () => {
    setGitHubApp(null);
    view.visit(projectId);
    view.repositoryCard('tolgee/app').shouldExist();
    view.openProviders().shouldShowGitHubNotSetUp();
  });
});

describe('Git integration, branch states', () => {
  const view = new E2GitView();

  beforeEach(() => {
    setFeature('GIT_INTEGRATION', true);
    setGitHubApp('e2e');
    gitIntegrationStatesTestData.clean();
    gitIntegrationStatesTestData.generateStandard().then((response) => {
      login('test_username');
      view.visit(response.body.projects[0].id);
    });
  });

  afterEach(() => {
    gitIntegrationStatesTestData.clean();
    setGitHubApp(null);
  });

  it('shows a branch whose changes wait', () => {
    view
      .repositoryCard('tolgee/app')
      .shouldHaveSchedule('QUIET')
      .shouldHaveStatus('waiting');
  });

  it('offers to reconnect after lost access', () => {
    view
      .repositoryCard('tolgee/web')
      .shouldHaveStatus('failing-access')
      .shouldOfferReconnect();
  });
});

describe('Git integration, pull request states', () => {
  const view = new E2GitView();

  beforeEach(() => {
    setFeature('GIT_INTEGRATION', true);
    setGitHubApp('e2e');
    gitIntegrationPullRequestStatesTestData.clean();
    gitIntegrationPullRequestStatesTestData
      .generateStandard()
      .then((response) => {
        login('test_username');
        view.stubBranchCheck().visit(response.body.projects[0].id);
      });
  });

  afterEach(() => {
    gitIntegrationPullRequestStatesTestData.clean();
    setGitHubApp(null);
  });

  it('shows a merged, an approved, a paused and a closed pull request', () => {
    view
      .repositoryCard('tolgee/app')
      .shouldHaveStatus('up-to-date')
      .shouldLinkPullRequest(1);
    view.repositoryCard('tolgee/repo-1').shouldHaveStatus('approved');
    view.repositoryCard('tolgee/repo-2').shouldHaveStatus('paused');
    view.repositoryCard('tolgee/repo-3').shouldHaveStatus('closed');
    view.repositoryCard('tolgee/repo-4').shouldHaveStatus('changed-in-git');
  });

  it('refreshes an up-to-date branch in place of a push', () => {
    const card = view.repositoryCard('tolgee/app');
    card.shouldHaveStatus('up-to-date').shouldNotOfferPush();
    view.shouldHaveCheckedBranches(1);

    card.clickRefresh();
    view.shouldHaveCheckedBranches(2);
  });

  it('replaces what was changed in Git only after a confirmation', () => {
    const card = view.repositoryCard('tolgee/repo-4').stubPush('PAUSED');

    card.clickPush();
    gcy('global-confirmation-cancel').click();
    card.shouldHaveStatus('changed-in-git').shouldNotHavePushed();

    card.clickPush();
    confirmStandard();
    card.shouldHavePushedConfirming('REPLACE_COMMITS');
  });

  it('updates an approved pull request only after a confirmation', () => {
    const card = view.repositoryCard('tolgee/repo-1').stubPush('APPROVED');

    card.clickPush();
    gcy('global-confirmation-cancel').click();
    card.shouldHaveStatus('approved').shouldNotHavePushed();

    card.clickPush();
    confirmStandard();
    card.shouldHavePushedConfirming('APPROVED');
  });

  it('resumes the updates of a paused pull request only after a confirmation', () => {
    const card = view.repositoryCard('tolgee/repo-2').stubPush('PAUSED');

    card.clickPush();
    gcy('global-confirmation-cancel').click();
    card.shouldHaveStatus('paused').shouldNotHavePushed();

    card.clickPush();
    confirmStandard();
    card.shouldHavePushedConfirming('REPLACE_COMMITS');
  });
});

describe('Git integration, preview', () => {
  const view = new E2GitView();

  beforeEach(() => {
    setFeature('GIT_INTEGRATION', true);
    setGitHubApp('e2e');
    gitIntegrationTestData.clean();
    gitIntegrationTestData.generateStandard().then((response) => {
      login('test_username');
      view.visit(response.body.projects[0].id);
    });
  });

  afterEach(() => {
    gitIntegrationTestData.clean();
    setGitHubApp(null);
  });

  it('shows what a push would change', () => {
    view
      .repositoryCard('tolgee/app')
      .openPreview()
      .shouldTarget('tolgee/app:main')
      .shouldHaveFiles(1)
      .shouldHaveFile('i18n/en.json');
  });

  it('pushes from the preview', () => {
    const card = view.repositoryCard('tolgee/app');
    card.openPreview().shouldHaveFile('i18n/en.json').push();
    card.shouldHaveStatus('pull-request').shouldHavePullRequestChanges(1);
  });

  it('has no preview and no update button once nothing waits', () => {
    const card = view.repositoryCard('tolgee/app');
    card.openPreview().push();
    card
      .shouldHaveStatus('pull-request')
      .shouldNotOfferPreview()
      .shouldNotOfferPush();
  });
});

describe('Git integration, branches', () => {
  const view = new E2GitView();
  let projectId: number;

  beforeEach(() => {
    setFeature('GIT_INTEGRATION', true);
    setFeature('BRANCHING', true);
    setGitHubApp('e2e');
    gitIntegrationBranchesTestData.clean();
    gitIntegrationBranchesTestData.generateStandard().then((response) => {
      projectId = response.body.projects[0].id;
      login('test_username');
    });
  });

  afterEach(() => {
    gitIntegrationBranchesTestData.clean();
    setGitHubApp(null);
  });

  it('adds a Tolgee branch, changes its Git branch and disconnects it', () => {
    stubGitBranches(['main', 'feature', 'release']);
    view.visit(projectId);
    const card = view.repositoryCard('tolgee/app');
    card.shouldPushTolgeeBranch('main', 'main');

    card.openAddBranch().shouldHaveGitBranch('feature').submit();
    card.shouldPushTolgeeBranch('feature', 'feature').shouldNotOfferAddBranch();

    card.configureBranch('feature').pickGitBranch('release').submit();
    card.shouldPushTolgeeBranch('feature', 'release');

    card.disconnectBranch('release').shouldNotHaveBranch('release');
  });
});

describe('Git integration, GitLab', () => {
  const view = new E2GitView();
  let projectId: number;

  beforeEach(() => {
    setFeature('GIT_INTEGRATION', true);
    gitIntegrationTestData.clean();
    gitIntegrationTestData.generateStandard().then((response) => {
      projectId = response.body.projects[0].id;
      login('test_username');
    });
  });

  afterEach(() => {
    gitIntegrationTestData.clean();
    setFeature('GIT_INTEGRATION', true);
  });

  it('connects a GitLab repository with an access token', () => {
    view.visit(projectId);
    view
      .openProviders()
      .chooseGitLab()
      .shouldNotAskForUrl()
      .typeToken('glpat-e2e')
      .submit()
      .selectRepository('tolgee/gitlab-app')
      .shouldHavePathStatus('FOUND')
      .connect();

    view
      .repositoryCard('tolgee/gitlab-app')
      .shouldExist()
      .shouldHaveBranch('main');
    view.openProviders().shouldOfferGitLabAsConnected();
  });

  it('keeps the token and skips the token step for the next repository', () => {
    view.visit(projectId);
    view
      .openProviders()
      .chooseGitLab()
      .typeToken('glpat-e2e')
      .submit()
      .selectRepository('tolgee/gitlab-app')
      .connect();

    view
      .openProviders()
      .chooseConnectedGitLab()
      .selectRepository('tolgee/gitlab-app')
      .shouldHavePathStatus('FOUND');
  });

  it('says under the field that GitLab rejected the token', () => {
    view.visit(projectId);
    view
      .openProviders()
      .chooseGitLab()
      .typeToken('rejected')
      .submitRefused()
      .shouldRejectToken();
  });

  it('asks for the address of a self-managed GitLab and refuses one that is not https', () => {
    view.visit(projectId);
    view
      .openProviders()
      .chooseGitLab()
      .chooseSelfManaged()
      .typeUrl('http://gitlab.example.com')
      .typeToken('glpat-e2e')
      .submitRefused()
      .shouldRefuseUrl();
  });

  it('adds another access token from the Connect form', () => {
    view.visit(projectId);
    const form = view
      .openProviders()
      .chooseGitLab()
      .typeToken('glpat-e2e')
      .submit();

    form.addAnotherAccessToken().shouldNotOfferBack().cancel();
    form.shouldAskForRepositoryFirst();

    form
      .addAnotherAccessToken()
      .typeToken('glpat-other')
      .submit()
      .pickOfferedRepository('tolgee/gitlab-app')
      .shouldHavePathStatus('FOUND');
  });
});

describe('Git integration, GitLab access token', () => {
  const view = new E2GitView();

  beforeEach(() => {
    setFeature('GIT_INTEGRATION', true);
    gitIntegrationGitLabTestData.clean();
    gitIntegrationGitLabTestData.generateStandard().then((response) => {
      login('test_username');
      view.visit(response.body.projects[0].id);
    });
  });

  afterEach(() => {
    gitIntegrationGitLabTestData.clean();
  });

  it('replaces the access token from a row that lost access', () => {
    view
      .repositoryCard('tolgee/app')
      .shouldHaveStatus('failing-access')
      .changeToken()
      .shouldOnlyAskForToken()
      .shouldNotOfferBack()
      .typeToken('rejected')
      .submitRefused()
      .shouldRejectToken()
      .typeToken('glpat-e2e')
      .submit();
  });

  it('names the access token in Edit and replaces it from there', () => {
    const edit = view
      .repositoryCard('tolgee/app')
      .openEdit()
      .shouldNameAccessToken('tolgee-bot');

    edit
      .changeAccessToken()
      .shouldOnlyAskForToken()
      .shouldNotOfferBack()
      .cancel();
    edit.shouldBeOpen();

    edit.changeAccessToken().typeToken('glpat-e2e').submit();
    edit.shouldBeOpen();
  });
});

/** The fake provider of the E2E backend has no list of branches. */
function stubGitBranches(names: string[], protectedNames: string[] = []) {
  cy.intercept('GET', '**/git-integration/available-repositories/*/branches*', {
    body: names.map((name) => ({
      name,
      isProtected: protectedNames.includes(name),
    })),
  });
}

function setGitHubApp(value: string | null) {
  ['appId', 'appSlug', 'privateKey', 'clientId', 'clientSecret'].forEach(
    (name) => setProperty(`git.github.${name}`, value)
  );
}
