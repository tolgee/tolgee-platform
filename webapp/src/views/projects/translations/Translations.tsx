import { useEffect, useMemo } from 'react';
import { T, useTranslate } from '@tolgee/react';
import { Box, Button, styled } from '@mui/material';
import { Link } from 'react-router-dom';

import { LINKS, PARAMS } from 'tg.constants/links';
import { useProject } from 'tg.hooks/useProject';
import { EmptyListPermissionBanner } from 'tg.component/common/EmptyListPermissionBanner';
import { EmptyListMessage } from 'tg.component/common/EmptyListMessage';
import { useProjectPermissions } from 'tg.hooks/useProjectPermissions';
import { useUrlSearchState } from 'tg.hooks/useUrlSearchState';
import {
  useGlobalActions,
  useGlobalContext,
} from 'tg.globalContext/GlobalContext';
import { TranslationsTaskDetail, TaskAllDonePlaceholder } from 'tg.ee';
import { EmptyState } from 'tg.component/common/EmptyState';

import {
  useTranslationsActions,
  useTranslationsSelector,
} from './context/TranslationsContext';
import { TranslationsTable } from './TranslationsTable/TranslationsTable';
import { TranslationsHeader } from './TranslationHeader/TranslationsHeader';
import { TranslationsList } from './TranslationsList/TranslationsList';
import { useTranslationsShortcuts } from './context/shortcuts/useTranslationsShortcuts';
import { BaseProjectView } from '../BaseProjectView';
import { TranslationsToolbar } from './TranslationsToolbar';
import { BatchOperationsChangeIndicator } from './BatchOperations/BatchOperationsChangeIndicator';
import { FloatingToolsPanel } from './ToolsPanel/FloatingToolsPanel';
import { countFilters } from './TranslationFilters/summary';
import { AiPlayground } from './ToolsPanel/AiPlayground';
import { GuestSuggestBar } from 'tg.views/projects/translations/GuestSuggestBar';
import { useIsGuest } from 'tg.globalContext/helpers';

const StyledContainer = styled('div')`
  display: grid;
  grid-template-columns: 1fr auto;
`;

export const Translations = () => {
  const { setQuickStartFloatingForced } = useGlobalActions();
  const prefilter = useTranslationsSelector((c) => c.prefilter);
  const quickStartEnabled = useGlobalContext((c) => c.quickStartGuide.enabled);
  const isGuest = useIsGuest();
  const { t } = useTranslate();
  const project = useProject();
  const projectPermissions = useProjectPermissions();

  const isLoading = useTranslationsSelector((c) => c.isLoading);
  const isFetching = useTranslationsSelector((c) => c.isFetching);
  const view = useTranslationsSelector((v) => v.view);
  const translations = useTranslationsSelector((c) => c.translations);
  const sidePanelWidth = useTranslationsSelector(
    (c) => c.layout.sidePanelWidth
  );
  const mainContentWidth = useTranslationsSelector(
    (c) => c.layout.mainContentWidth
  );

  const filtersOrSearchApplied = useTranslationsSelector((c) =>
    Boolean(countFilters(c.filters) !== 0 || c.urlSearch)
  );

  const memoizedFiltersOrSearchApplied = useMemo(
    () => filtersOrSearchApplied,
    [translations]
  );

  const { setSearchImmediate, setFilters } = useTranslationsActions();

  const { onKey } = useTranslationsShortcuts();

  const branchingDisabled = prefilter?.task !== undefined;

  useEffect(() => {
    document.body?.addEventListener('keydown', onKey);
    return () => document.body?.removeEventListener('keydown', onKey);
  }, [onKey]);

  const translationsEmpty = !translations?.length;

  const canAdd = projectPermissions.satisfiesPermission('keys.create');

  const [_, setNewDialog] = useUrlSearchState('create', {
    defaultVal: 'false',
  });

  const handleAddTranslation = () => {
    setNewDialog('true');
  };

  const handleClearFilters = () => {
    setSearchImmediate('');
    setFilters({});
  };

  // hide quick start panel
  useEffect(() => {
    if (sidePanelWidth && quickStartEnabled) {
      setQuickStartFloatingForced(true);
      return () => {
        setQuickStartFloatingForced(false);
      };
    }
  }, [sidePanelWidth, quickStartEnabled]);

  const loading = isLoading || isFetching;
  const showPermissionBanner =
    !canAdd && !prefilter && translations && !loading;

  const renderPlaceholder = () =>
    memoizedFiltersOrSearchApplied ? (
      <EmptyListMessage
        loading={loading}
        hint={
          <Button onClick={handleClearFilters} color="primary">
            <T keyName="translations_nothing_found_action" />
          </Button>
        }
      >
        <T keyName="translations_nothing_found" />
      </EmptyListMessage>
    ) : prefilter?.task && prefilter.taskFilterNotDone ? (
      <EmptyState loading={loading}>
        <TaskAllDonePlaceholder
          taskNumber={prefilter.task}
          projectId={project.id}
        />
      </EmptyState>
    ) : (
      <div>
        {showPermissionBanner && (
          <EmptyListPermissionBanner
            organizationId={project.organizationOwner?.id}
          >
            <T keyName="empty_list_no_permission_keys" />
          </EmptyListPermissionBanner>
        )}
        <EmptyListMessage
          loading={loading}
          hint={
            canAdd && (
              <>
                <Button onClick={handleAddTranslation} color="primary">
                  <T keyName="translations_no_translations_action" />
                </Button>
                <Box display="inline" p={1}>
                  |
                </Box>
                <Button
                  component={Link}
                  to={LINKS.PROJECT_INTEGRATE.build({
                    [PARAMS.PROJECT_ID]: project.id,
                  })}
                  color="primary"
                >
                  <T keyName="translations_no_translations_integrate" />
                </Button>
              </>
            )
          }
        >
          <T keyName="translations_no_translations" />
        </EmptyListMessage>
      </div>
    );

  return (
    <BaseProjectView
      windowTitle={t('translations_view_title')}
      navigation={[
        [
          t('translations_view_title'),
          LINKS.PROJECT_TRANSLATIONS.build({
            [PARAMS.PROJECT_ID]: project.id,
          }),
        ],
      ]}
      wrapperProps={{ style: { paddingBottom: 0, paddingTop: '3px' } }}
      rightPanelContent={(width) => <AiPlayground width={width} />}
      branching={!branchingDisabled}
    >
      <BatchOperationsChangeIndicator />
      {isGuest && <GuestSuggestBar />}
      <TranslationsHeader />
      <StyledContainer>
        {translationsEmpty ? (
          renderPlaceholder()
        ) : view === 'TABLE' ? (
          <TranslationsTable key="table" width={mainContentWidth} />
        ) : (
          <TranslationsList key="list" width={mainContentWidth} />
        )}
        {Boolean(sidePanelWidth) && (
          <FloatingToolsPanel width={sidePanelWidth} />
        )}
      </StyledContainer>
      <TranslationsToolbar />
      <TranslationsTaskDetail />
    </BaseProjectView>
  );
};
