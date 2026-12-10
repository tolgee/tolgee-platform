import { ProjectDTO } from '../../../../../webapp/src/service/response.types';
import { internalFetch } from '../common';
import {
  cleanTestData,
  generateTestDataObject,
  TestDataStandardResponse,
} from './generator';
import { components } from '../../../../../webapp/src/service/apiSchema.generated';

export type PermissionModelScopes =
  components['schemas']['PermissionModel']['scopes'];

export type SuggestionMode =
  components['schemas']['ProjectModel']['suggestionsMode'];
export type TranslationProtection =
  components['schemas']['ProjectModel']['translationProtection'];

export const ssoOrganizationsLoginTestData = generateTestDataObject(
  'sso-organizations-login'
);

export const organizationTestData = generateTestDataObject('organizations');
export const aiReviewTestData = generateTestDataObject('ai-review');

export const communityContributionData = generateTestDataObject(
  'community-contribution'
);

export const membersCommunityData = generateTestDataObject('members-community');

export const organizationNewTestData =
  generateTestDataObject('organization-new');

export const languagesTestData = generateTestDataObject('languages');

export const commentsTestData = generateTestDataObject('translation-comments');

export const translationSingleTestData =
  generateTestDataObject('translation-single');

export const poMsgctxtTestData = generateTestDataObject('po-msgctxt');

export const importTestData = {
  clean: () => cleanTestData('import'),
  generateBasic: () => internalFetch('e2e-data/import/generate'),
  generateApplicable: () =>
    internalFetch('e2e-data/import/generate-applicable'),
  generateAllSelected: () =>
    internalFetch('e2e-data/import/generate-all-selected'),
  generateLotOfData: () =>
    internalFetch('e2e-data/import/generate-lot-of-data'),
  generateBase: () => internalFetch('e2e-data/import/generate-base'),
  generateWithManyLanguages: () =>
    internalFetch('e2e-data/import/generate-many-languages'),
  generateWithLongText: () =>
    internalFetch('e2e-data/import/generate-with-long-text'),
};

export const importNamespacesTestData =
  generateTestDataObject('import-namespaces');

export const projectListData = generateTestDataObject(
  'projects-list-dashboard'
);

export const publicProjectsData = {
  ...generateTestDataObject('public-projects'),
  generateFew: () => internalFetch('e2e-data/public-projects/generate-few'),
};

export const communityStatsData = generateTestDataObject('community-stats');

export const projectTestData = generateTestDataObject('projects');

export const exportTagFilterTestData =
  generateTestDataObject('export-tag-filter');

export const exportSettingsTestData = generateTestDataObject('export-settings');

export const projectSwitchingTestData =
  generateTestDataObject('project-switching');

export const apiKeysTestData = generateTestDataObject('api-keys');

export const patsTestData = generateTestDataObject('pat');

export const oauth2ConsentTestData = generateTestDataObject('oauth2-consent');

export const goToProjectTestData = generateTestDataObject('go-to-project');
export const sessionsTestData = generateTestDataObject('sessions');

export const connectedAppsTestData = generateTestDataObject('connected-apps');

export const languagePermissionsData = generateTestDataObject(
  'language-permissions'
);

export const contentDeliveryTestData =
  generateTestDataObject('content-delivery');

export const webhooksTestData = generateTestDataObject('webhooks');

export const gitIntegrationTestData = generateTestDataObject('git-integration');

export const gitIntegrationGitLabTestData = generateTestDataObject(
  'git-integration-gitlab'
);

export const gitIntegrationBranchesTestData = generateTestDataObject(
  'git-integration-branches'
);

export const gitIntegrationStatesTestData = generateTestDataObject(
  'git-integration-states'
);

export const gitIntegrationPullRequestStatesTestData = generateTestDataObject(
  'git-integration-pull-request-states'
);

export const contentDeliveryBranchingTestData = generateTestDataObject(
  'content-delivery-branching'
);

export const generateExampleKeys = (
  projectId: number,
  numberOfExamples: number
) =>
  internalFetch(
    `e2e-data/translations/generate/${projectId}/${numberOfExamples}`
  );

export const translationsTestData = {
  generateExampleKeys: (projectId: number, numberOfExamples: number) =>
    internalFetch(
      `e2e-data/translations/generate/${projectId}/${numberOfExamples}`
    ).then((r) => r.body as ProjectDTO),

  cleanupForFilters: () =>
    internalFetch('e2e-data/translations/cleanup-for-filters'),

  generateForFilters: () =>
    internalFetch('e2e-data/translations/generate-for-filters').then(
      (r) => r.body as ProjectDTO
    ),

  generateForDescriptionFilters: () =>
    internalFetch(
      'e2e-data/translations/generate-for-description-filters'
    ).then((r) => r.body as ProjectDTO),

  generateForPluralFilters: () =>
    internalFetch('e2e-data/translations/generate-for-plural-filters').then(
      (r) => r.body as ProjectDTO
    ),
};

export const translationsDisabled = generateTestDataObject(
  'translation-disabled'
);

export const emptyProjectTestData = generateTestDataObject('empty-project');

export const selfHostedLimitsTestData =
  generateTestDataObject('self-hosted-limits');

export const translationsNsAndTagsTestData =
  generateTestDataObject('ns-and-tags');

export const projectLeavingTestData = generateTestDataObject('project-leaving');

export const projectTransferringTestData = generateTestDataObject(
  'project-transferring'
);

export const avatarTestData = generateTestDataObject('avatars');

export const administrationTestData = generateTestDataObject('administration');

export const translationWebsocketsTestData = generateTestDataObject(
  'websocket-translations'
);

export const userDeletionTestData = generateTestDataObject('user-deletion');

export const formerUserTestData = generateTestDataObject('former-user');

export const namespaces = generateTestDataObject('namespaces');

export const scopedSearch = generateTestDataObject('scoped-search');

export const tasks = generateTestDataObject('task');

export const prompt = generateTestDataObject('prompt');

export const batchJobs = generateTestDataObject('batch-jobs');

export const branchTestData = generateTestDataObject('branch');

export const branchMergeTestData = generateTestDataObject('branch-merge');

export const glossaryTestData = generateTestDataObject('glossary');

export const translationMemoryTestData =
  generateTestDataObject('translation-memory');

export const tmSuggestionsTestData = generateTestDataObject('tm-suggestions');

export const notificationTestData = generateTestDataObject('notification');

export const workNotificationsTestData =
  generateTestDataObject('work-notifications');

export const commentMentionsTestData =
  generateTestDataObject('comment-mentions');

export const authProviderChange = generateTestDataObject(
  'auth-provider-change'
);

export const labelsTestData = generateTestDataObject('label');

export const softDeleteKeysTestData =
  generateTestDataObject('soft-delete-keys');

export const charLimitTestData = generateTestDataObject('char-limit');

export const translationCopyTestData =
  generateTestDataObject('translation-copy');

export const suggestionsTestData = {
  ...generateTestDataObject('suggestions'),
  generate: (props?: {
    suggestionsMode?: SuggestionMode;
    translationProtection?: TranslationProtection;
    disableTranslation?: boolean;
  }) =>
    internalFetch(
      `e2e-data/suggestions/generate?suggestionsMode=${
        props?.suggestionsMode ?? 'DISABLED'
      }&translationProtection=${
        props?.translationProtection ?? 'NONE'
      }&disableTranslation=${props?.disableTranslation ?? false}`
    ) as Cypress.Chainable<Cypress.Response<TestDataStandardResponse>>,
};

export const sensitiveOperationProtectionTestData = {
  ...generateTestDataObject('sensitive-operation-protection'),
  getOtp: () =>
    internalFetch(`e2e-data/sensitive-operation-protection/get-totp`),
};

export const passkeysTestData = {
  ...generateTestDataObject('passkeys'),
  getTotp: () =>
    internalFetch(`e2e-data/passkeys/get-totp`).then(
      (r) => r.body.otp as string
    ),
  getNonSuperToken: (username: string) =>
    internalFetch(
      `e2e-data/passkeys/non-super-token?username=${encodeURIComponent(
        username
      )}`
    ).then((r) => r.body.accessToken as string),
  disableUser: (username: string) =>
    internalFetch(
      `e2e-data/passkeys/disable-user?username=${encodeURIComponent(username)}`
    ),
};

export type PermissionsOptions = {
  scopes: PermissionModelScopes;
  translateLanguageTags?: string[];
  viewLanguageTags?: string[];
  stateChangeLanguageTags?: string[];
};

export const generatePermissionsData = {
  generate: (options: Partial<PermissionsOptions>, useNamespaces = false) => {
    const params = new URLSearchParams();
    Object.entries(options).forEach(([key, values]) => {
      values.forEach((value) => {
        params.append(key, value);
      });
    });
    params.append('useNamespaces', String(useNamespaces));
    return internalFetch(
      `e2e-data/permissions/generate-with-user?${params.toString()}`
    );
  },
  clean: () => {
    return internalFetch('e2e-data/permissions/clean');
  },
};

export function getUserByUsernameFromTestData(
  data: TestDataStandardResponse,
  username: string
) {
  return data.users.find((user) => user.username === username);
}

export function getOrganizationByNameFromTestData(
  data: TestDataStandardResponse,
  name: string
) {
  return data.organizations.find((organization) => organization.name === name);
}

export function getGlossaryByNameFromOrganizationData(
  data: TestDataStandardResponse['organizations'][number],
  name: string
) {
  return data.glossaries.find((glossary) => glossary.name === name);
}

export function getGlossaryByNameFromTestData(
  data: TestDataStandardResponse,
  orgName: string,
  name: string
) {
  const organization = getOrganizationByNameFromTestData(data, orgName);
  return getGlossaryByNameFromOrganizationData(organization, name);
}

export function getProjectByNameFromTestData(
  data: TestDataStandardResponse,
  name: string
) {
  return data.projects.find((project) => project.name === name);
}

export function getInvitationsByProjectIdFromTestData(
  data: TestDataStandardResponse,
  projectId: number
) {
  return data.invitations.filter((i) => i.projectId === projectId);
}

export const qaTestData = generateTestDataObject('qa');
