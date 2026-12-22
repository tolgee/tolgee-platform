/* eslint-disable no-restricted-imports */
import { OrganizationSsoView } from '../views/organizations/sso/OrganizationSsoView';
import { RecaptchaProvider } from '../component/common/RecaptchaProvider';
import { T, useTranslate } from '@tolgee/react';
import { BookClosed, ClipboardCheck, File06 } from '@untitled-ui/icons-react';
import { Link, Route, Switch, useRouteMatch } from 'react-router-dom';
import { Badge, Box, MenuItem } from '@mui/material';

import { billingModule } from 'tg.billing/billingModule';
import { moduleErrorTranslator } from '../translationTools/moduleErrorTranslator';

import { addUserMenuItems } from '../component/security/UserMenu/UserMenuItems';
import { PublicOnlyRoute } from '../component/common/PublicOnlyRoute';
import { PrivateRoute } from '../component/common/PrivateRoute';
import { LINKS, PARAMS } from '../constants/links';
import { MyTasksView } from '../ee/task/views/myTasks/MyTasksView';
import { useGlobalContext } from '../globalContext/GlobalContext';
import { SessionsSection } from 'tg.ee.module/sessions/SessionsSection';
import { ConnectedAppsSection } from 'tg.ee.module/connectedApps/ConnectedAppsSection';
import {
  useConfig,
  useEnabledFeatures,
  useIsEmailVerified,
} from 'tg.globalContext/helpers';
import { useQaChecksEnabled } from 'tg.ee.module/qa/hooks/useQaChecksEnabled';
import { useUserTasks } from '../globalContext/useUserTasks';
import { AdministrationEeLicenseView } from 'tg.ee.module/billing/administration/AdministrationEeLicenseView';
import { SlackApp } from '../ee/organizationApps/SlackApp';
import { ProjectTasksView } from '../ee/task/views/projectTasks/ProjectTasksView';
import { addOperations } from '../views/projects/translations/BatchOperations/operations';
import { OperationTaskCreate } from '../ee/batchOperations/OperationTaskCreate';
import { OperationTaskAddKeys } from '../ee/batchOperations/OperationTaskAddKeys';
import { OperationTaskRemoveKeys } from '../ee/batchOperations/OperationTaskRemoveKeys';
import { useTranslationsSelector } from '../views/projects/translations/context/TranslationsContext';
import { useProjectPermissions } from '../hooks/useProjectPermissions';
import { useProject } from '../hooks/useProject';
import { addPanel } from '../views/projects/translations/ToolsPanel/panelsList';
import { tasksCount, TasksPanel } from '../ee/task/components/TasksPanel';
import { addDeveloperViewItems } from '../views/projects/developer/developerViewItems';
import { StorageList } from '../ee/developer/storage/StorageList';
import { WebhookList } from '../ee/developer/webhook/WebhookList';
import {
  addProjectMenuItems,
  ProjectMenuItem,
} from 'tg.views/projects/projectMenu/ProjectMenu';
import { addAdministrationMenuItems } from '../views/administration/components/BaseAdministrationView';
import { SsoLoginView } from '../ee/security/Sso/SsoLoginView';
import { OperationOrderTranslation } from '../views/projects/translations/BatchOperations/OperationOrderTranslation';
import { BillingMenuItemsProps } from './EeModuleType';
import { OrganizationLlmProvidersView } from '../ee/llm/OrganizationLLMProviders/OrganizationLlmProvidersView';
import { GlossariesListView } from '../ee/glossary/views/GlossariesListView';
import { TranslationMemoriesListView } from '../ee/translationMemory/views/TranslationMemoriesListView';
import { TranslationMemoryView } from '../ee/translationMemory/views/TranslationMemoryView';
export { useGlossaryTermHighlights } from '../ee/glossary/hooks/useGlossaryTermHighlights';
export { GlossaryTermPreview } from '../ee/glossary/components/GlossaryTermPreview';
import {
  GlossariesPanel,
  useGlossariesCount,
} from '../ee/glossary/components/GlossariesPanel';
import {
  QaChecksPanel,
  useQaChecksCount,
} from '../ee/qa/components/QaChecksPanel';
export { QaBadge } from '../ee/qa/components/QaBadge';
export { useQaChecksEnabled } from '../ee/qa/hooks/useQaChecksEnabled';
export { useQaDisabledLanguageIds } from '../ee/qa/hooks/useQaDisabledLanguageIds';
export { QaLanguageStats } from '../ee/qa/components/QaLanguageStats';
export { QaCheckItem } from '../ee/qa/components/QaCheckItem';
export { QaIssueHighlight } from '../ee/qa/components/QaIssueHighlight';
export {
  SubfilterQaChecks,
  getQaChecksFiltersLength,
  getQaChecksFiltersName,
} from '../ee/qa/components/SubfilterQaChecks';
export {
  SubfilterTasks,
  getTaskFiltersLength,
  getTaskFiltersName,
} from '../ee/task/components/SubfilterTasks';
import { GlossaryRouter } from '../ee/glossary/views/GlossaryRouter';
import { createAdder } from '../fixtures/pluginAdder';
import { ProjectSettingsTab } from '../views/projects/project/ProjectSettingsView';
import { OperationAssignTranslationLabel } from '../ee/batchOperations/OperationAssignTranslationLabel';
import { OperationUnassignTranslationLabel } from '../ee/batchOperations/OperationUnassignTranslationLabel';
import { ProjectSettingsLabels } from '../ee/translationLabels/ProjectSettingsLabels';
import { ProjectSettingsQa } from '../ee/qa/components/ProjectSettingsQa';
import { OperationQaRecheck } from '../ee/qa/components/OperationQaRecheck';
import { OperationAiReview } from 'tg.ee.module/aiReview/batch/OperationAiReview';
import { BranchesView } from '../ee/branching/BranchesView';
import { BranchMergePage } from '../ee/branching/BranchMergePage';
import { DocumentsView } from 'tg.ee.module/documents/DocumentsView';
import { ProjectLanguagesProvider } from 'tg.hooks/ProjectLanguagesProvider';
import { DocumentView } from 'tg.ee.module/documents/DocumentView';
import { Branch } from '../component/CustomIcons';
import { QaCheck } from '../component/CustomIcons';

export { ProjectSettingsTranslationMemory } from '../ee/translationMemory/components/projectSettings/ProjectSettingsTranslationMemory';
export { SourceChangeSettings as ProjectSettingsSourceChange } from 'tg.ee.module/aiReview/settings/SourceChangeSettings';
export { DocumentSettings as ProjectSettingsDocuments } from 'tg.ee.module/documents/DocumentSettings';
export { TaskReference } from '../ee/task/components/TaskReference';
export { BranchReference } from '../ee/branching/components/BranchReference';
export { TranslationTaskIndicator } from '../ee/task/components/TranslationTaskIndicator';
export { PermissionsAdvancedEe } from '../ee/PermissionsAdvanced/PermissionsAdvancedEe';
export { TranslationsTaskDetail } from '../ee/task/components/TranslationsTaskDetail';
export { PrefilterTask } from '../ee/task/components/PrefilterTask';
export { PrefilterTaskHideDoneSwitch as PrefilterTaskShowDoneSwitch } from '../ee/task/components/PrefilterTaskHideDoneSwitch';
export { TaskAllDonePlaceholder } from '../ee/task/components/TaskAllDonePlaceholder';
export { OrderTranslationsDialog } from '../ee/orderTranslations/OrderTranslationsDialog';
export { AgencyLabel } from '../ee/orderTranslations/AgencyLabel';
export { TaskItem } from '../ee/task/components/TaskItem';
export { TaskFilterPopover } from '../ee/task/components/taskFilter/TaskFilterPopover';
export type { TaskFilterType } from '../ee/task/components/taskFilter/TaskFilterPopover';
export { TaskInfoMessage } from '../ee/task/components/TaskInfoMessage';
export { AiPrompt } from '../ee/llm/AiPrompt/AiPrompt';
export { AiContextData } from '../ee/llm/AiContextData/AiContextData';
export { AiPromptsList } from '../ee/llm/AiPromptsList/AiPromptsList';
export { AiReviewRulesView } from 'tg.ee.module/aiReview/rules/AiReviewRulesView';
export { useAiReviewFeatureEnabled } from 'tg.ee.module/aiReview/hooks/useAiReviewFeatureEnabled';
export { useAiReviewActive } from 'tg.ee.module/aiReview/hooks/useAiReviewActive';
export { AiReviewCellButton } from 'tg.ee.module/aiReview/translations/AiReviewCellButton';
export { getAiReviewCellVisibility } from 'tg.ee.module/aiReview/translations/aiReviewVisibility';
export {
  SubfilterAiReview,
  getAiReviewFiltersLength,
  getAiReviewFiltersName,
} from 'tg.ee.module/aiReview/translations/SubfilterAiReview';
export { AiReviewPlaygroundResult } from 'tg.ee.module/aiReview/translations/AiReviewPlaygroundResult';

export { GlobalLimitPopover } from '../ee/billing/limitPopover/GlobalLimitPopover';
export { CriticalUsageCircle } from '../ee/billing/component/CriticalUsageCircle';
export { usePlanLimitBanner } from '../ee/billing/component/PlanLimitBanner';
export { usePastDueBanner } from '../ee/billing/component/PastDueBanner';
export { TrialAnnouncement } from '../ee/billing/component/topBar/TrialAnnouncement';
export { TrialChip } from '../ee/billing/component/topBar/TrialChip';
export { OnboardingSurveyGate } from 'tg.billing/onboardingSurvey/OnboardingSurveyGate';

moduleErrorTranslator.translate = billingModule.translateError;

export const billingMenuItems = billingModule.billingMenuItems as React.FC<
  React.PropsWithChildren<BillingMenuItemsProps>
>[];
export const apps = [SlackApp] as React.FC<React.PropsWithChildren<unknown>>[];
export const AccountSessions = SessionsSection;
export const AccountConnectedApps = ConnectedAppsSection;

export const routes = {
  Root: () => {
    return (
      <Switch>
        <PublicOnlyRoute exact path={LINKS.SSO_LOGIN.template}>
          <RecaptchaProvider>
            <SsoLoginView />
          </RecaptchaProvider>
        </PublicOnlyRoute>
        <PrivateRoute exact path={LINKS.MY_TASKS.template}>
          <MyTasksView />
        </PrivateRoute>
      </Switch>
    );
  },
  Administration: () => (
    <>
      <Switch>
        <PrivateRoute exact path={LINKS.ADMINISTRATION_EE_LICENSE.template}>
          <AdministrationEeLicenseView />
        </PrivateRoute>
      </Switch>
      <billingModule.AdministrationRoutes />
    </>
  ),
  Organization: () => {
    const config = useConfig();
    return (
      <>
        {config.llm.enabled && (
          <PrivateRoute path={LINKS.ORGANIZATION_LLM_PROVIDERS.template}>
            <OrganizationLlmProvidersView />
          </PrivateRoute>
        )}
        <billingModule.OrganizationRoutes />
        <PrivateRoute path={LINKS.ORGANIZATION_SSO.template}>
          <OrganizationSsoView />
        </PrivateRoute>
        <PrivateRoute exact path={LINKS.ORGANIZATION_GLOSSARIES.template}>
          <GlossariesListView />
        </PrivateRoute>
        <PrivateRoute exact path={LINKS.ORGANIZATION_GLOSSARY.template}>
          <GlossaryRouter />
        </PrivateRoute>
        <PrivateRoute
          exact
          path={LINKS.ORGANIZATION_TRANSLATION_MEMORIES.template}
        >
          <TranslationMemoriesListView />
        </PrivateRoute>
        <PrivateRoute
          exact
          path={LINKS.ORGANIZATION_TRANSLATION_MEMORY.template}
        >
          <TranslationMemoryView />
        </PrivateRoute>
      </>
    );
  },
  Project: () => (
    <Switch>
      <Route path={LINKS.PROJECT_TASKS.template}>
        <ProjectTasksView />
      </Route>
      <PrivateRoute exact path={LINKS.PROJECT_DOCUMENTS.template}>
        <ProjectLanguagesProvider>
          <DocumentsView />
        </ProjectLanguagesProvider>
      </PrivateRoute>
      <PrivateRoute exact path={LINKS.PROJECT_DOCUMENT.template}>
        <ProjectLanguagesProvider>
          <DocumentView />
        </ProjectLanguagesProvider>
      </PrivateRoute>
      <Route path={LINKS.PROJECT_BRANCHES_MERGE.template}>
        <BranchMergePage />
      </Route>
      <Route path={LINKS.PROJECT_BRANCHES.template}>
        <BranchesView />
      </Route>
    </Switch>
  ),
};

export function useUserTaskCount() {
  const userInfo = useGlobalContext((context) => context.initialData.userInfo);
  const isEmailVerified = useIsEmailVerified();
  const loadable = useUserTasks({ enabled: !!userInfo && isEmailVerified });
  return loadable.data?.page?.totalElements ?? 0;
}

export const useAddBatchOperations = () => {
  const project = useProject();
  const { satisfiesPermission } = useProjectPermissions();
  const prefilteredTask = useTranslationsSelector(
    (c) => c.prefilter?.task !== undefined
  );
  const labels = useTranslationsSelector((c) => c.labels);

  const { isEnabled } = useEnabledFeatures();
  const canEditTasks = satisfiesPermission('tasks.edit');
  const canEditTranslations = satisfiesPermission('translations.edit');
  const canAssignLabels = satisfiesPermission('translation-labels.assign');
  const taskFeature = isEnabled('TASKS');
  const labelFeature = isEnabled('TRANSLATION_LABELS');
  const orderTranslationsFeature = isEnabled('ORDER_TRANSLATION');
  const qaChecksEnabled = useQaChecksEnabled();
  const aiReviewFeature = isEnabled('AI_REVIEW');
  const canBatchMachine = satisfiesPermission('translations.batch-machine');
  const { t } = useTranslate();

  return addOperations([
    {
      items: [
        {
          id: 'ai_review',
          label: t('batch_operations_ai_review'),
          enabled: canBatchMachine,
          hidden: !aiReviewFeature || !project.useAiReview,
          component: OperationAiReview,
        },
      ],
      placement: { position: 'after', value: 'machine_translate' },
    },
    {
      items: [
        {
          id: 'task_create',
          label: t('batch_operations_create_task'),
          divider: true,
          enabled: canEditTasks,
          hidden: !taskFeature,
          component: OperationTaskCreate,
        },
        {
          id: 'task_add_keys',
          label: t('batch_operations_task_add_keys'),
          enabled: canEditTasks,
          hidden:
            prefilteredTask || (!taskFeature && !orderTranslationsFeature),
          component: OperationTaskAddKeys,
        },
        {
          id: 'task_remove_keys',
          label: t('batch_operations_task_remove_keys'),
          enabled: canEditTasks,
          hidden:
            !prefilteredTask || (!taskFeature && !orderTranslationsFeature),
          component: OperationTaskRemoveKeys,
        },
        {
          id: 'order_translation',
          label: t('batch_operations_order_translation'),
          enabled: canEditTasks,
          hidden: !orderTranslationsFeature || project.type === 'DOCUMENTS',
          component: OperationOrderTranslation,
        },
      ],
      placement: { position: 'after', value: 'export_translations' },
    },
    {
      items: [
        {
          id: 'qa_recheck',
          label: t('batch_operations_rerun_qa_checks'),
          divider: true,
          enabled: canEditTranslations,
          hidden: !qaChecksEnabled,
          component: OperationQaRecheck,
        },
      ],
      placement: { position: 'after', value: 'export_translations' },
    },
    {
      items: [
        {
          id: 'assign_translation_labels',
          label: t('batch_operations_assign_translation_labels'),
          enabled: canAssignLabels,
          hidden: !labelFeature || labels.length === 0,
          component: OperationAssignTranslationLabel,
        },
        {
          id: 'unassign_translation_labels',
          label: t('batch_operations_unassign_translation_labels'),
          enabled: canAssignLabels,
          hidden: !labelFeature || labels.length === 0,
          component: OperationUnassignTranslationLabel,
        },
      ],
      placement: { position: 'after', value: 'remove_tags' },
    },
  ]);
};

export const translationPanelAdder = addPanel(
  [
    {
      id: 'tasks',
      icon: <ClipboardCheck />,
      name: <T keyName="translation_tools_tasks" />,
      component: TasksPanel,
      itemsCountFunction: tasksCount,
      displayPanel: ({ projectPermissions }) =>
        projectPermissions.satisfiesPermission('tasks.view'),
      hideWhenCountZero: true,
      hideCount: true,
    },
  ],
  { position: 'after', value: 'history' }
);

export const glossaryPanelAdder = addPanel(
  [
    {
      id: 'glossaries',
      icon: <BookClosed />,
      name: <T keyName="translation_tools_glossaries" />,
      component: GlossariesPanel,
      itemsCountFunction: useGlossariesCount,
      displayPanel: ({ editEnabled }) => editEnabled,
    },
  ],
  { position: 'after', value: 'translation_memory' }
);

export const qaChecksPanelAdder = addPanel(
  [
    {
      id: 'qa_checks',
      icon: <QaCheck />,
      name: <T keyName="translation_tools_qa_checks" />,
      component: QaChecksPanel,
      itemsCountFunction: useQaChecksCount,
    },
  ],
  { position: 'before', value: 'comments' }
);

export const useAddDeveloperViewItems = () => {
  const { t } = useTranslate();
  return addDeveloperViewItems(
    [
      {
        value: 'storage',
        tab: {
          label: t('developer_menu_storage'),
          dataCy: 'developer-menu-storage',
          condition: ({ satisfiesPermission }) =>
            satisfiesPermission('content-delivery.manage'),
        },
        link: LINKS.PROJECT_STORAGE,
        component: StorageList,
      },
      {
        value: 'webhooks',
        tab: {
          label: t('developer_menu_webhooks'),
          dataCy: 'developer-menu-webhooks',
          condition: ({ satisfiesPermission }) =>
            satisfiesPermission('webhooks.manage'),
        },
        link: LINKS.PROJECT_WEBHOOKS,
        component: WebhookList,
      },
    ],
    { position: 'after', value: 'content-delivery' }
  );
};

export const useAddUserMenuItems = () => {
  const taskCount = useUserTaskCount();
  const isEmailVerified = useIsEmailVerified();
  return addUserMenuItems(
    [
      {
        Component: ({ onClose }) => {
          const { t } = useTranslate();

          return (
            <MenuItem
              component={Link}
              to={LINKS.MY_TASKS.build()}
              selected={location.pathname === LINKS.MY_TASKS.build()}
              onClick={onClose}
              data-cy="user-menu-my-tasks"
              sx={{
                display: 'flex',
                justifyContent: 'space-between',
                paddingRight: 3,
              }}
            >
              <Box>{t('user_menu_my_tasks')}</Box>
              <Badge badgeContent={taskCount} color="primary" />
            </MenuItem>
          );
        },
        enabled: isEmailVerified,
        id: 'my-tasks',
      },
    ],
    { position: 'start' }
  );
};

export const useAddProjectMenuItems = () => {
  const { t } = useTranslate();

  const addDocuments = addProjectMenuItems(
    [
      {
        id: 'documents',
        condition: ({ project, satisfiesPermission }) =>
          project.type === 'DOCUMENTS' && satisfiesPermission('keys.view'),
        link: LINKS.PROJECT_DOCUMENTS,
        icon: File06,
        text: t('project_menu_documents'),
        dataCy: 'project-menu-item-documents',
        matchAsPrefix: true,
      },
    ],
    { position: 'after', value: 'dashboard' }
  );

  const addOthers = addProjectMenuItems(
    [
      {
        id: 'branches',
        condition: ({ project }) =>
          project.useBranching && project.type !== 'DOCUMENTS',
        link: LINKS.PROJECT_BRANCHES,
        icon: Branch,
        text: t('project_menu_branches'),
        dataCy: 'project-menu-item-branches',
        matchAsPrefix: true,
      },
      {
        id: 'tasks',
        condition: ({ satisfiesPermission }) =>
          satisfiesPermission('tasks.view'),
        link: LINKS.PROJECT_TASKS,
        icon: ClipboardCheck,
        text: t('project_menu_tasks'),
        dataCy: 'project-menu-item-tasks',
        matchAsPrefix: true,
      },
    ],
    {
      position: 'after',
      value: 'translations',
    }
  );

  return (items: ProjectMenuItem[]) => addDocuments(addOthers(items));
};

export const useAddAdministrationMenuItems = () => {
  const { t } = useTranslate();
  const config = useConfig();
  const billingMenuItems = billingModule.useAdministrationMenuItems();

  return addAdministrationMenuItems(
    [
      {
        id: 'license',
        link: LINKS.ADMINISTRATION_EE_LICENSE,
        label: t('administration_ee_license'),
        condition: () => true,
      },
      ...billingMenuItems.map((item) => ({
        ...item,
        condition: () => config.billing.enabled,
      })),
    ],
    { position: 'after', value: 'users' }
  );
};

export const useAddProjectSettingsTabs = (projectId: number) => {
  const { t } = useTranslate();
  const qaRouteMatch = useRouteMatch(LINKS.PROJECT_EDIT_QA.template);
  const labelsRouteMatch = useRouteMatch(LINKS.PROJECT_EDIT_LABELS.template);
  const tabsAdder = createAdder<ProjectSettingsTab>({
    referencingProperty: 'value',
  });

  return (originalTabs: ProjectSettingsTab[]) => {
    let tabs = originalTabs;
    tabs = tabsAdder(
      [
        {
          value: 'qa',
          label: t('project_settings_menu_qa_checks'),
          link: LINKS.PROJECT_EDIT_QA.build({
            [PARAMS.PROJECT_ID]: projectId,
          }),
          dataCy: 'project-settings-menu-qa',
          component: ProjectSettingsQa,
          enabled: true,
          routeMatch: qaRouteMatch,
        },
      ],
      {
        position: 'after',
        value: 'advanced',
        fallbackPosition: 'start',
      }
    )(tabs);

    tabs = tabsAdder(
      [
        {
          value: 'labels',
          label: t('project_settings_menu_labels'),
          link: LINKS.PROJECT_EDIT_LABELS.build({
            [PARAMS.PROJECT_ID]: projectId,
          }),
          dataCy: 'project-settings-menu-labels',
          component: ProjectSettingsLabels,
          enabled: true,
          routeMatch: labelsRouteMatch,
        },
      ],
      {
        position: 'after',
        value: 'qa',
        fallbackPosition: 'start',
      }
    )(tabs);

    return tabs;
  };
};
