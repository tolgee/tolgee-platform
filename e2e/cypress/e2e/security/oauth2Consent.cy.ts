import {
  deleteUserSql,
  internalFetch,
  login,
} from '../../common/apiCalls/common';
import { oauth2ConsentTestData } from '../../common/apiCalls/testData/testData';
import { API_URL, HOST, PASSWORD } from '../../common/constants';
import { waitForGlobalLoading } from '../../common/loading';
import { scopeCheckbox } from '../../common/permissionsMenu';
import { loginWithFakeGithub } from '../../common/login';
import { gcyAdvanced } from '../../common/shared';
import { getInput } from '../../common/xPath';

const CLIENT_ID = 'tolgee-browser-extension';
const REDIRECT_URI = `${API_URL}/internal/e2e-data/oauth2-consent/callback`;
// A fixed PKCE pair: challenge = base64url(sha256(verifier)). The code is never exchanged here, so the verifier is
// never needed — the challenge only has to be well-formed for /oauth2/authorize to accept the request.
const CODE_CHALLENGE = '9fa4Kxg-kvmCollzytmpG-4BeAy0obZey5rQMBKBXVc';
// Reaching the consent screen is a redirect plus the screen's own API calls, and leaving it is another navigation. On
// a backend that has just started that comfortably exceeds the default command timeout, so these steps get their own
// budget rather than relying on retries — PR runs have none.
const NAVIGATION_TIMEOUT = 60000;

// Must be registered for the extension in BOTH e2e/docker-compose.yml and application-e2e.yaml.
const SITE_REDIRECT_URI = 'https://e2e-site.test/callback';
// The CLI is registered on every instance whose issuer resolves, with no redirect URI configured for it. The port is
// ignored on a loopback redirect, so this one is accepted without anything listening behind it.
const CLI_CLIENT_ID = 'tolgee-cli';
const CLI_REDIRECT_URI = 'http://127.0.0.1:53211/callback';

const authorizeUrl = (
  scope: string,
  clientId: string = CLIENT_ID,
  redirectUri: string = REDIRECT_URI
) =>
  `${API_URL}/oauth2/authorize?response_type=code` +
  `&client_id=${encodeURIComponent(clientId)}` +
  `&redirect_uri=${encodeURIComponent(redirectUri)}` +
  `&scope=${encodeURIComponent(scope)}` +
  `&state=e2e-state` +
  `&code_challenge=${CODE_CHALLENGE}` +
  `&code_challenge_method=S256`;

describe('OAuth2 consent', () => {
  let projectName: string;
  // The fixture decides how it must be addressed as a CIMD client; see OAuth2ConsentE2eDataController.
  let cimdBaseUrl: string;

  before(() => {
    internalFetch('e2e-data/oauth2-consent/cimd-base-url').then(({ body }) => {
      cimdBaseUrl = body.baseUrl;
    });
  });

  beforeEach(() => {
    oauth2ConsentTestData.clean({ failOnStatusCode: false });
    oauth2ConsentTestData
      .generateStandard()
      .then((r) => r.body)
      .then(({ users, projects }) => {
        projectName = projects[0].name;
        login(users[0].username);
        // The consent screen authenticates with the stored webapp JWT, so the app has to be loaded once for that JWT
        // to be in local storage.
        cy.visit(HOST);
        waitForGlobalLoading();
      });
  });

  afterEach(() => {
    oauth2ConsentTestData.clean({ failOnStatusCode: false });
  });

  it('shows what is being requested and returns a code on approval', () => {
    cy.visit(
      authorizeUrl(
        'keys.view translations.view translations.edit translations.state-edit'
      )
    );

    cy.gcy('oauth2-consent', { timeout: NAVIGATION_TIMEOUT }).should(
      'be.visible'
    );
    cy.gcy('oauth2-consent-unverified').should('not.exist');
    cy.gcy('oauth2-consent-subtitle').should('be.visible');
    // Keys holds more scopes than this app asked for, so its one scope is named rather than collapsed.
    gcyAdvanced({ value: 'oauth2-consent-scope', scope: 'keys.view' }).should(
      'exist'
    );
    // Translations has nothing left to grant, so the group says that in one chip instead of naming each one.
    gcyAdvanced({ value: 'oauth2-consent-scope', scope: '_all' }).should(
      'exist'
    );
    gcyAdvanced({
      value: 'oauth2-consent-scope',
      scope: 'translations.edit',
    }).should('not.exist');

    // Nothing is pre-selected: the widest grant has to be asked for.
    cy.gcy('oauth2-consent-allow').should('be.disabled');
    cy.gcy('oauth2-consent-project-all').click();
    cy.gcy('oauth2-consent-allow').click();

    cy.url({ timeout: NAVIGATION_TIMEOUT }).should('include', 'code=');
    cy.url().should('include', 'state=e2e-state');
  });

  it('names the scopes when the resource has more to grant than the app asked for', () => {
    cy.visit(authorizeUrl('translations.view translations.edit'));

    cy.gcy('oauth2-consent', { timeout: NAVIGATION_TIMEOUT }).should(
      'be.visible'
    );
    gcyAdvanced({ value: 'oauth2-consent-scope', scope: '_all' }).should(
      'not.exist'
    );
    gcyAdvanced({
      value: 'oauth2-consent-scope',
      scope: 'translations.edit',
    }).should('exist');
  });

  it('asks for the password when the session never passed one, and approves once it is given', () => {
    // Logging in answers with a super token, so the only way to reach the dialog is a token that never passed a
    // password check — which is exactly the session an attacker holding a lifted JWT would have.
    internalFetch('e2e-data/oauth2-consent/non-super-jwt').then(({ body }) => {
      cy.window().then((w) => w.localStorage.setItem('jwtToken', body.jwt));
    });

    cy.visit(authorizeUrl('keys.view translations.view'));

    cy.gcy('oauth2-consent', { timeout: NAVIGATION_TIMEOUT }).should(
      'be.visible'
    );
    cy.gcy('oauth2-consent-project-all').click();
    cy.gcy('oauth2-consent-allow').click();

    cy.gcy('sensitive-protection-dialog').should('be.visible');
    cy.url().should('not.include', 'code=');

    cy.gcy('sensitive-dialog-password-input').type(PASSWORD);
    cy.gcy('sensitive-protection-dialog')
      .findDcy('global-form-save-button')
      .click();

    cy.url({ timeout: NAVIGATION_TIMEOUT }).should('include', 'code=');
    cy.url().should('include', 'state=e2e-state');
  });

  it('says so when the code goes to an application on the user machine', () => {
    cy.visit(
      authorizeUrl('translations.view', CLI_CLIENT_ID, CLI_REDIRECT_URI)
    );

    cy.gcy('oauth2-consent', { timeout: NAVIGATION_TIMEOUT }).should(
      'be.visible'
    );
    cy.gcy('oauth2-consent-destination')
      .findDcy('oauth2-consent-local-app')
      .should('be.visible');
    cy.gcy('oauth2-consent-destination-site').should('not.exist');
    gcyAdvanced({
      value: 'oauth2-consent-title',
      'app-name': 'Tolgee CLI',
    }).should('be.visible');
    cy.gcy('oauth2-consent-origin').should('not.exist');
    cy.gcy('oauth2-consent-unverified').should('not.exist');
  });

  it('asks whether the user started the sign-in, with no destination, for the extension going to a site', () => {
    cy.visit(authorizeUrl('translations.view', CLIENT_ID, SITE_REDIRECT_URI));

    cy.gcy('oauth2-consent', { timeout: NAVIGATION_TIMEOUT }).should(
      'be.visible'
    );
    cy.gcy('oauth2-consent-destination').should('be.visible');
    cy.gcy('oauth2-consent-destination-site').should('not.exist');
    cy.gcy('oauth2-consent-local-app').should('not.exist');
    cy.gcy('oauth2-consent-origin').should('not.exist');
    cy.gcy('oauth2-consent-unverified').should('not.exist');
  });

  it('renders the unverified-app treatment for a CIMD client', () => {
    cy.visit(
      authorizeUrl(
        'translations.view',
        `${cimdBaseUrl}/cimd-client`,
        `${cimdBaseUrl}/callback`
      )
    );

    cy.gcy('oauth2-consent', { timeout: NAVIGATION_TIMEOUT }).should(
      'be.visible'
    );
    cy.gcy('oauth2-consent-unverified-warning').should('be.visible');
    cy.gcy('oauth2-consent-title').should('not.have.attr', 'data-cy-app-name');
    cy.gcy('oauth2-consent-title').should('not.contain', 'E2E Unverified App');
    cy.gcy('oauth2-consent-subtitle').should('not.exist');
    cy.gcy('oauth2-consent-app-name').should('contain', 'E2E Unverified App');
    cy.gcy('oauth2-consent-origin').should(
      'contain',
      new URL(cimdBaseUrl).origin
    );
    cy.gcy('oauth2-consent-unverified').find('img').should('not.exist');
    cy.gcy('oauth2-consent-unverified')
      .findDcy('oauth2-consent-local-app')
      .should('be.visible');
    cy.gcy('oauth2-consent-destination-site').should('not.exist');
    cy.gcy('oauth2-consent-destination').should('not.exist');
  });

  it('keeps the unverified warning and says the code stays on this computer for a local unverified app', () => {
    cy.visit(
      authorizeUrl(
        'translations.view',
        `${cimdBaseUrl}/cimd-client`,
        CLI_REDIRECT_URI
      )
    );

    cy.gcy('oauth2-consent', { timeout: NAVIGATION_TIMEOUT }).should(
      'be.visible'
    );
    cy.gcy('oauth2-consent-unverified-warning')
      .findDcy('oauth2-consent-local-app')
      .should('be.visible');
    cy.gcy('oauth2-consent-destination').should('not.exist');
  });

  // No fixture can serve a metadata document from a non-loopback https host, so the two answers an outside web app
  // gets from the backend are put in place of the extension's. OAuth2WebClientConsentTest pins the backend's side.
  const answerAsOutsideWebApp = ({ verified }: { verified: boolean }) =>
    cy.intercept('GET', '/v2/oauth2/consent-info*', (req) =>
      req.continue((res) => {
        res.body = {
          ...res.body,
          appName: 'Web Agent',
          verified,
          redirectsToLocalApp: false,
          redirectHost: 'agent.example',
          clientOrigin: 'https://agent.example',
        };
      })
    );

  it('names a verified outside web app in the title and says which site gets the access, in one block', () => {
    answerAsOutsideWebApp({ verified: true });
    cy.visit(authorizeUrl('translations.view'));

    cy.gcy('oauth2-consent', { timeout: NAVIGATION_TIMEOUT }).should(
      'be.visible'
    );
    gcyAdvanced({
      value: 'oauth2-consent-title',
      'app-name': 'Web Agent',
    }).should('be.visible');
    cy.gcy('oauth2-consent-destination')
      .findDcyAdvanced({
        value: 'oauth2-consent-destination-site',
        host: 'agent.example',
      })
      .should('be.visible');
    cy.gcy('oauth2-consent-origin').should('contain', 'https://agent.example');
    cy.gcy('oauth2-consent-unverified-warning').should('not.exist');
    cy.gcy('oauth2-consent-app-name').should('not.exist');
  });

  it('keeps an unverified outside web app out of the title and puts the site into the warning, in one block', () => {
    answerAsOutsideWebApp({ verified: false });
    cy.visit(authorizeUrl('translations.view'));

    cy.gcy('oauth2-consent', { timeout: NAVIGATION_TIMEOUT }).should(
      'be.visible'
    );
    cy.gcy('oauth2-consent-title').should('not.have.attr', 'data-cy-app-name');
    cy.gcy('oauth2-consent-subtitle').should('not.exist');
    cy.gcy('oauth2-consent-unverified-warning')
      .findDcyAdvanced({
        value: 'oauth2-consent-destination-site',
        host: 'agent.example',
      })
      .should('be.visible');
    cy.gcy('oauth2-consent-destination').should('not.exist');
    cy.gcy('oauth2-consent-app-name').should('contain', 'Web Agent');
  });

  it('forwards the resource indicator into the authorize call', () => {
    const mcpResource = `${HOST}/mcp/developer`;
    cy.intercept('POST', '/v2/oauth2/authorize').as('authorize');

    cy.visit(
      authorizeUrl('keys.view translations.view') +
        `&resource=${encodeURIComponent(mcpResource)}`
    );

    cy.wait('@authorize', { timeout: NAVIGATION_TIMEOUT })
      .its('request.body.resource')
      .should('eq', mcpResource);
    cy.gcy('oauth2-consent', { timeout: NAVIGATION_TIMEOUT }).should(
      'be.visible'
    );
  });

  it('redirects with access_denied when the user denies', () => {
    cy.visit(authorizeUrl('keys.view translations.view'));

    cy.gcy('oauth2-consent', { timeout: NAVIGATION_TIMEOUT }).should(
      'be.visible'
    );
    cy.gcy('oauth2-consent-deny').click();

    cy.url({ timeout: NAVIGATION_TIMEOUT }).should(
      'include',
      'error=access_denied'
    );
    cy.url().should('include', 'state=e2e-state');
    cy.url().should('not.include', 'code=');
  });

  // What the grant is bound to is asserted in OAuth2AuthorizationCodeFlowTest; this pins the browser-observable half.
  it('will not approve a single-project grant until a project is picked', () => {
    cy.visit(authorizeUrl('keys.view translations.view'));

    cy.gcy('oauth2-consent', { timeout: NAVIGATION_TIMEOUT }).should(
      'be.visible'
    );
    cy.gcy('oauth2-consent-project-one').click();
    cy.gcy('oauth2-consent-allow').should('be.disabled');

    cy.gcy('project-select').click();
    gcyAdvanced({
      value: 'project-search-select-item',
      'project-name': projectName,
    }).click();

    cy.gcy('oauth2-consent-allow').should('not.be.disabled').click();
    cy.url({ timeout: NAVIGATION_TIMEOUT }).should('include', 'code=');
  });

  it('lets the user narrow the requested scopes before approving', () => {
    cy.visit(authorizeUrl('keys.view translations.view translations.edit'));

    cy.gcy('oauth2-consent', { timeout: NAVIGATION_TIMEOUT }).should(
      'be.visible'
    );
    cy.gcy('oauth2-consent-modify').click();
    cy.gcy('oauth2-consent-scopes').should('be.visible');

    scopeCheckbox('keys.view').find('input').should('be.disabled');

    // Only keys.view and translations.view are locked as required for this client
    // (OAuth2ClientRegistry.browserExtension).
    scopeCheckbox('translations.edit').find('input').should('be.checked');
    scopeCheckbox('translations.edit').click();
    scopeCheckbox('translations.edit').find('input').should('not.be.checked');

    cy.gcy('oauth2-consent-project-all').click();
    cy.gcy('oauth2-consent-allow').click();
    cy.url({ timeout: NAVIGATION_TIMEOUT }).should('include', 'code=');
  });

  it('deselects everything the client did not require', () => {
    cy.visit(authorizeUrl('keys.view translations.view translations.edit'));

    cy.gcy('oauth2-consent', { timeout: NAVIGATION_TIMEOUT }).should(
      'be.visible'
    );
    cy.gcy('oauth2-consent-modify').click();
    cy.gcy('oauth2-consent-scopes').should('be.visible');

    cy.gcy('oauth2-consent-deselect-all').click();

    scopeCheckbox('translations.edit').find('input').should('not.be.checked');
    // keys.view and translations.view are required by this client, so they are locked and stay.
    scopeCheckbox('keys.view').find('input').should('be.checked');
    scopeCheckbox('translations.view').find('input').should('be.checked');
  });
});

const ORGANIZATION_SCOPES = [
  'organization-glossaries.manage',
  'organization-glossary-terms.manage',
  'organization-projects.create',
];
// What the published Chrome plugin requests (chrome-plugin src/constants.ts OAUTH_SCOPES).
const BROWSER_EXTENSION_SCOPES = [
  'keys.view',
  'translations.view',
  'translations.edit',
  'translations.state-edit',
  'translations.suggest',
  'translation-suggestions.own-access',
  'translation-suggestions.manage',
  'keys.create',
  'keys.edit',
  'screenshots.view',
  'screenshots.upload',
  'screenshots.delete',
];
const MEMBER_ORGANIZATION_NAME = 'OAuth2 Consent Member Organization';
const SINGLE_ORGANIZATION_USERNAME = 'oauth2ConsentSingleOrganizationUser';

describe('OAuth2 consent with organization permissions', () => {
  let organizationIdByName: Record<string, number>;
  let projectIdByName: Record<string, number>;
  let ownOrganizationName: string;

  const open = (
    scope = `keys.view translations.view ${ORGANIZATION_SCOPES.join(' ')}`,
    query = ''
  ) => {
    cy.intercept('POST', '/v2/oauth2/consent').as('consent');
    cy.visit(authorizeUrl(scope) + query);
    cy.gcy('oauth2-consent', { timeout: NAVIGATION_TIMEOUT }).should(
      'be.visible'
    );
  };

  const chooseSingleOrganization = () =>
    gcyAdvanced({
      value: 'oauth2-consent-organization-choice',
      choice: 'one',
    }).click();

  const approve = () => {
    cy.gcy('oauth2-consent-allow').click();
    return cy.wait('@consent').then(({ request, response }) => {
      expect(response?.statusCode).to.eq(200);
      return request.body;
    });
  };

  beforeEach(() => {
    oauth2ConsentTestData.clean({ failOnStatusCode: false });
    oauth2ConsentTestData
      .generateStandard()
      .then((r) => r.body)
      .then(({ users, organizations, projects }) => {
        organizationIdByName = Object.fromEntries(
          organizations.map((o) => [o.name, o.id])
        );
        projectIdByName = Object.fromEntries(
          projects.map((p) => [p.name, p.id])
        );
        ownOrganizationName = users[0].username;
        login(users[0].username);
        cy.visit(HOST);
        waitForGlobalLoading();
      });
  });

  afterEach(() => {
    oauth2ConsentTestData.clean({ failOnStatusCode: false });
  });

  it('defaults to all projects in all organizations with every organization permission', () => {
    open();

    gcyAdvanced({ value: 'oauth2-consent-organization-choice', choice: 'all' })
      .find('input')
      .should('be.checked');
    cy.gcy('oauth2-consent-organization-select').should('not.exist');
    ORGANIZATION_SCOPES.forEach((scope) =>
      gcyAdvanced({ value: 'oauth2-consent-organization-scope', scope }).should(
        'be.visible'
      )
    );
    cy.gcy('oauth2-consent-project-all').find('input').should('be.checked');

    approve().then((body) => {
      expect(body).not.to.have.property('organizationId');
      expect(body.projectScope).to.eq('ALL_PROJECTS');
      expect(body.scopes).to.include.members(ORGANIZATION_SCOPES);
    });
  });

  it('lists only the chosen organization projects and drops project creation for a single project', () => {
    open();
    chooseSingleOrganization();
    cy.gcy('oauth2-consent-organization-select').should(
      'contain',
      ownOrganizationName
    );

    cy.gcy('oauth2-consent-project-one').click();
    cy.gcy('project-select').click();
    gcyAdvanced({
      value: 'project-search-select-item',
      'project-name': 'OAuth2 Consent Second Project',
    }).should('be.visible');
    gcyAdvanced({
      value: 'project-search-select-item',
      'project-name': 'OAuth2 Consent Member Project',
    }).should('not.exist');
    gcyAdvanced({
      value: 'project-search-select-item',
      'project-name': 'OAuth2 Consent Project',
    }).click();

    gcyAdvanced({
      value: 'oauth2-consent-organization-scope',
      scope: 'organization-projects.create',
    }).should('not.exist');
    cy.gcy('oauth2-consent-create-projects-off').should('be.visible');

    approve().then((body) => {
      expect(body.organizationId).to.eq(
        organizationIdByName[ownOrganizationName]
      );
      expect(body.projectScope).to.eq('SINGLE_PROJECT');
      expect(body.scopes).to.include.members([
        'organization-glossaries.manage',
        'organization-glossary-terms.manage',
      ]);
      expect(body.scopes).not.to.include('organization-projects.create');
    });
  });

  it('allows only all projects for all organizations and names no organization', () => {
    open();

    cy.gcy('oauth2-consent-project-one').find('input').should('be.disabled');
    cy.gcy('oauth2-consent-project-all').find('input').should('be.checked');

    approve().then((body) => {
      expect(body).not.to.have.property('organizationId');
      expect(body.projectScope).to.eq('ALL_PROJECTS');
      expect(body.scopes).to.include.members(ORGANIZATION_SCOPES);
    });
  });

  it('lets the user untick an organization permission', () => {
    open();

    cy.gcy('oauth2-consent-organization-permissions-modify').click();
    scopeCheckbox('organization-projects.create').click();
    scopeCheckbox('organization-projects.create')
      .find('input')
      .should('not.be.checked');

    approve().then((body) => {
      expect(body.scopes).to.include('organization-glossaries.manage');
      expect(body.scopes).not.to.include('organization-projects.create');
    });
  });

  it('deselects every organization permission like the project permissions do', () => {
    open();

    cy.gcy('oauth2-consent-organization-permissions-modify').click();
    cy.gcy('oauth2-consent-organization-permissions-modify').should(
      'not.exist'
    );
    cy.gcy('oauth2-consent-organization-permissions-deselect-all').click();
    ORGANIZATION_SCOPES.forEach((scope) =>
      scopeCheckbox(scope as Parameters<typeof scopeCheckbox>[0])
        .find('input')
        .should('not.be.checked')
    );

    approve().then((body) => {
      ORGANIZATION_SCOPES.forEach((scope) =>
        expect(body.scopes).not.to.include(scope)
      );
    });
  });

  it('explains why a plain member gets no organization permissions and sends none', () => {
    open();
    chooseSingleOrganization();

    cy.gcy('oauth2-consent-organization-select')
      .find('[tabindex="0"]')
      .focus()
      .type('{enter}');
    gcyAdvanced({
      value: 'switch-popover-item',
      name: MEMBER_ORGANIZATION_NAME,
    }).click();

    cy.gcy('oauth2-consent-organization-permissions-unavailable').should(
      'be.visible'
    );
    cy.gcy('oauth2-consent-organization-permissions-modify').should(
      'not.exist'
    );

    approve().then((body) => {
      expect(body.organizationId).to.eq(
        organizationIdByName[MEMBER_ORGANIZATION_NAME]
      );
      expect(body.projectScope).to.eq('ALL_PROJECTS');
      ORGANIZATION_SCOPES.forEach((scope) =>
        expect(body.scopes).not.to.include(scope)
      );
    });
  });

  it('names the only organization instead of offering a choice', () => {
    login(SINGLE_ORGANIZATION_USERNAME);
    cy.visit(HOST);
    waitForGlobalLoading();
    open();

    cy.gcy('oauth2-consent-organization-name').should(
      'contain',
      SINGLE_ORGANIZATION_USERNAME
    );
    cy.gcy('oauth2-consent-organization-choice').should('not.exist');

    approve().then((body) => {
      expect(body.organizationId).to.eq(
        organizationIdByName[SINGLE_ORGANIZATION_USERNAME]
      );
    });
  });

  it('starts on the hinted project in the organization that owns it', () => {
    const projectId = projectIdByName['OAuth2 Consent Member Project'];
    open(undefined, `&project=${projectId}`);

    cy.gcy('oauth2-consent-organization-select').should(
      'contain',
      MEMBER_ORGANIZATION_NAME
    );
    cy.gcy('oauth2-consent-project-one').find('input').should('be.checked');

    approve().then((body) => {
      expect(body.organizationId).to.eq(
        organizationIdByName[MEMBER_ORGANIZATION_NAME]
      );
      expect(body.projectScope).to.eq('SINGLE_PROJECT');
      expect(body.projectId).to.eq(projectId);
    });
  });

  it('approves the browser extension sign-in for its hinted project without asking for an organization', () => {
    const projectId = projectIdByName['OAuth2 Consent Member Project'];
    open(BROWSER_EXTENSION_SCOPES.join(' '), `&project=${projectId}`);

    cy.gcy('oauth2-consent-organization').should('not.exist');
    cy.gcy('oauth2-consent-organization-permissions').should('not.exist');
    cy.gcy('oauth2-consent-project-one').find('input').should('be.checked');

    approve().then((body) => {
      expect(body).not.to.have.property('organizationId');
      expect(body.projectScope).to.eq('SINGLE_PROJECT');
      expect(body.projectId).to.eq(projectId);
      expect(body.scopes).to.include.members([
        'keys.view',
        'translations.view',
      ]);
    });
    cy.url({ timeout: NAVIGATION_TIMEOUT })
      .should('include', 'code=')
      .and('include', 'state=e2e-state');
  });

  it('warns and preselects nothing when the browser extension hints a project the user cannot reach', () => {
    open(BROWSER_EXTENSION_SCOPES.join(' '), '&project=9999999');

    cy.gcy('oauth2-consent-project-inaccessible').should('be.visible');
    cy.gcy('oauth2-consent-organization').should('not.exist');
    cy.gcy('oauth2-consent-project-one').find('input').should('not.be.checked');
    cy.gcy('oauth2-consent-project-all').find('input').should('not.be.checked');
    cy.gcy('oauth2-consent-allow').should('be.disabled');
  });

  it('keeps the screen and the request as before when no organization permission is requested', () => {
    open('keys.view translations.view');

    cy.gcy('oauth2-consent-organization').should('not.exist');
    cy.gcy('oauth2-consent-organization-permissions').should('not.exist');
    cy.gcy('oauth2-consent-project-all').click();

    approve().then((body) => {
      expect(body).not.to.have.property('organizationId');
    });
  });
});

describe('OAuth2 consent from a signed-out session', () => {
  const GITHUB_USERNAME = 'oauth2-consent-github@doe.com';
  let username: string;

  const assertConsentReached = () => {
    cy.gcy('oauth2-consent', { timeout: NAVIGATION_TIMEOUT }).should(
      'be.visible'
    );
    cy.location('pathname').should('eq', '/oauth2/consent');
  };

  const assertSentToLogin = () => {
    cy.location('pathname', { timeout: NAVIGATION_TIMEOUT }).should(
      'eq',
      '/login'
    );
  };

  beforeEach(() => {
    deleteUserSql(GITHUB_USERNAME);
    oauth2ConsentTestData.clean({ failOnStatusCode: false });
    oauth2ConsentTestData
      .generateStandard()
      .then((r) => r.body)
      .then(({ users }) => {
        username = users[0].username;
      });
  });

  afterEach(() => {
    deleteUserSql(GITHUB_USERNAME);
    oauth2ConsentTestData.clean({ failOnStatusCode: false });
  });

  it('returns to the consent screen after signing in with a password', () => {
    cy.visit(authorizeUrl('translations.view'));
    assertSentToLogin();

    cy.xpath(getInput('username')).type(username);
    cy.xpath(getInput('password')).type(PASSWORD);
    cy.gcy('login-button').click();

    assertConsentReached();
  });

  it('returns to the consent screen after signing in with a third party', () => {
    cy.visit(authorizeUrl('translations.view'));
    assertSentToLogin();

    loginWithFakeGithub(GITHUB_USERNAME);

    assertConsentReached();
  });
});
