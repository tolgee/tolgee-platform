import { useBranchFromUrlPath } from 'tg.component/branching/useBranchFromUrlPath';
import { useProject } from 'tg.hooks/useProject';
import { useUrlSearch } from 'tg.hooks/useUrlSearch';
import { TranslationsContextProvider } from './context/TranslationsContext';
import { KeySingle } from './KeySingle/KeySingle';
import { useUrlSearchState } from 'tg.hooks/useUrlSearchState';
import { QUERY } from 'tg.constants/links';
import { useAiReviewFeatureEnabled, useQaChecksEnabled } from 'tg.ee';

export const SingleKeyView = () => {
  const project = useProject();
  const branchName = useBranchFromUrlPath();
  const qaChecksEnabled = useQaChecksEnabled();
  const aiReviewFeatureEnabled = useAiReviewFeatureEnabled();
  const keyId = Number(useUrlSearch().id as string);
  const keyName = useUrlSearch().key as string;
  const keyNamespace = useUrlSearch().ns as string;

  const [aiPlayground] = useUrlSearchState(QUERY.TRANSLATIONS_AI_PLAYGROUND, {
    defaultVal: undefined,
    history: false,
  });

  return (
    <TranslationsContextProvider
      projectId={project.id}
      branchName={branchName}
      baseLang={project.baseLanguage?.tag}
      keyId={keyId}
      keyName={keyName}
      keyNamespace={keyNamespace}
      pageSize={1}
      aiPlayground={Boolean(aiPlayground)}
      qaChecksEnabled={qaChecksEnabled}
      aiReviewFeatureEnabled={aiReviewFeatureEnabled}
    >
      <KeySingle keyName={keyName} keyId={keyId} />
    </TranslationsContextProvider>
  );
};
