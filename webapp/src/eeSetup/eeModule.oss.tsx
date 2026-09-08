import React, { ReactElement } from 'react';
import {
  AiReviewCellButtonProps,
  AiReviewPlaygroundResultProps,
  SubfilterAiReviewProps,
  BillingMenuItemsProps,
  GlossaryTermHighlightModel,
  GlossaryTermHighlightsProps,
  GlossaryTermPreviewProps,
  QaLanguageStatsProps,
  QaBadgeProps,
  QaIssueHighlightProps,
  SubfilterQaChecksProps,
  OnboardingSurveyGateProps,
  SubfilterTasksProps,
} from './EeModuleType';
import type { FiltersInternal } from 'tg.views/projects/translations/TranslationFilters/tools';
import type { components } from 'tg.service/apiSchema.generated';

const NotIncludedInOss = (name: string): ((props?: any) => any) => {
  function NotIncludedInOss(props: any, ref: any) {
    return (
      <div {...props} ref={ref}>
        Not included in OSS ({name})
      </div>
    );
  }
  return React.forwardRef(NotIncludedInOss);
};

const Empty: (props?: any) => any = () => {
  return null;
};

export const TaskReference = NotIncludedInOss('TaskReference');
export const BranchReference = NotIncludedInOss('BranchReference');
export const PermissionsAdvancedEe = NotIncludedInOss('PermissionsAdvancedEe');
export const GlobalLimitPopover = Empty;
export const billingMenuItems = [] as React.FC<
  React.PropsWithChildren<BillingMenuItemsProps>
>[];
export const apps = [] as React.FC<React.PropsWithChildren<unknown>>[];
// Session listing and revocation are EE-only endpoints; OSS renders nothing.
export const AccountSessions = Empty;
export const AccountConnectedApps = Empty;
export const AgencyLabel = NotIncludedInOss('AgencyLabel');
export const OrderTranslationsDialog = Empty;
export const TaskItem = Empty;
export const TaskFilterPopover = Empty;
export const TaskAllDonePlaceholder = Empty;
export const QaBadge = (_props: QaBadgeProps) => Empty() as JSX.Element;
export const useQaChecksEnabled = (): boolean => false;
export const useQaDisabledLanguageIds = (): Set<number> => new Set();
export const QaLanguageStats = (_props: QaLanguageStatsProps) =>
  Empty() as JSX.Element;
export const QaCheckItem = Empty;
export const QaIssueHighlight = ({ text }: QaIssueHighlightProps) =>
  (<>{text}</>) as JSX.Element;
export const SubfilterQaChecks = (_props: SubfilterQaChecksProps) =>
  Empty() as JSX.Element;
export const getQaChecksFiltersLength = (_value: FiltersInternal) => 0;
export const getQaChecksFiltersName = (
  _value: FiltersInternal
): JSX.Element | undefined => undefined;
export const SubfilterTasks = (_props: SubfilterTasksProps) =>
  Empty() as JSX.Element;
export const getTaskFiltersLength = (_value: FiltersInternal) => 0;
export const getTaskFiltersName = (
  _value: FiltersInternal
): JSX.Element | undefined => undefined;

export const routes = {
  Root: Empty,
  Administration: Empty,
  Organization: Empty,
  Project: Empty,
};
export const useUserTaskCount = () => 0;
export const TranslationTaskIndicator = NotIncludedInOss(
  'TranslationTaskIndicator'
);
export const PrefilterTask = NotIncludedInOss('PrefilterTask');
export const PrefilterTaskShowDoneSwitch = NotIncludedInOss(
  'PrefilterTaskShowDoneSwitch'
);
export const TranslationsTaskDetail = Empty;

export const useAddDeveloperViewItems = () => (existingItems) => existingItems;
export const useAddBatchOperations = () => (existingItems) => existingItems;
export const translationPanelAdder = (existingItems) => existingItems;
export const glossaryPanelAdder = (existingItems) => existingItems;
export const qaChecksPanelAdder = (existingItems) => existingItems;
export const useAddProjectMenuItems = () => (existingItems) => existingItems;
export const useAddUserMenuItems = () => (existingItems) => existingItems;
export const useAddAdministrationMenuItems = () => (existingItems) =>
  existingItems;
export const TrialAnnouncement = Empty;
export const TrialChip = Empty;
export const TaskInfoMessage = Empty;

export const CriticalUsageCircle = Empty;
export const usePlanLimitBanner = Empty;
export const usePastDueBanner = Empty;
export const AiPrompt = Empty;
export const AiContextData = Empty;
export const AiPromptsList = Empty;
export const AiReviewRulesView = Empty;
export const useAiReviewFeatureEnabled = () => false;
export const useAiReviewActive = () => false;
export const AiReviewCellButton = (_props: AiReviewCellButtonProps) =>
  Empty() as JSX.Element;
export const getAiReviewCellVisibility = (
  _aiReview:
    | components['schemas']['TranslationAiReviewSummaryModel']
    | undefined
): 'badge' | 'hover' | 'none' => 'none';
export const SubfilterAiReview = (_props: SubfilterAiReviewProps) =>
  Empty() as JSX.Element;
export const AiReviewPlaygroundResult = (
  _props: AiReviewPlaygroundResultProps
) => Empty() as JSX.Element;
export const getAiReviewFiltersLength = (_value: FiltersInternal) => 0;
export const getAiReviewFiltersName = (
  _value: FiltersInternal
): JSX.Element | undefined => undefined;

export const useGlossaryTermHighlights = (
  props: GlossaryTermHighlightsProps
): GlossaryTermHighlightModel[] => [];

export const GlossaryTermPreview: React.VFC<GlossaryTermPreviewProps> =
  NotIncludedInOss('Glossaries');
export const ProjectSettingsTranslationMemory = Empty;
export const ProjectSettingsSourceChange = Empty;

export const useAddProjectSettingsTabs =
  (projectId: number) => (existingItems) =>
    existingItems;

export const OnboardingSurveyGate = ({
  children,
}: OnboardingSurveyGateProps): ReactElement | null => <>{children}</>;
