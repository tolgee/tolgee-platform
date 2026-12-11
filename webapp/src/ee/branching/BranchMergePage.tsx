import { useProject } from 'tg.hooks/useProject';
import { TranslationsContextProvider } from 'tg.views/projects/translations/context/TranslationsContext';
import { useBranchFromUrlPath } from 'tg.component/branching/useBranchFromUrlPath';
import { useQaChecksEnabled } from 'tg.ee.module/qa/hooks/useQaChecksEnabled';
import { useAiReviewFeatureEnabled } from 'tg.ee.module/aiReview/hooks/useAiReviewFeatureEnabled';
import { BranchMergeDetail } from './merge/BranchMergeDetail';

export const BranchMergePage = () => {
  const project = useProject();
  const branchName = useBranchFromUrlPath();
  const qaChecksEnabled = useQaChecksEnabled();
  const aiReviewFeatureEnabled = useAiReviewFeatureEnabled();

  return (
    <TranslationsContextProvider
      projectId={project.id}
      branchName={branchName}
      baseLang={project.baseLanguage?.tag}
      aiPlayground={false}
      qaChecksEnabled={qaChecksEnabled}
      aiReviewFeatureEnabled={aiReviewFeatureEnabled}
    >
      <BranchMergeDetail />
    </TranslationsContextProvider>
  );
};
