import { Box, Checkbox, styled } from '@mui/material';
import { useTranslate } from '@tolgee/react';

import {
  BranchMergeChangeModel,
  BranchMergeConflictModel,
  BranchMergeModel,
} from 'tg.ee.module/branching/merge/types';
import { ConflictKeyPanel } from 'tg.ee.module/branching/merge/components/changes/ConflictKeyPanel';
import { PlaceholderKeyPanel } from 'tg.ee.module/branching/merge/components/changes/PlaceholderKeyPanel';
import { SingleKeyPanel } from 'tg.ee.module/branching/merge/components/changes/SingleKeyPanel';

const ConflictColumns = styled(Box)`
  display: flex;
  gap: ${({ theme }) => theme.spacing(2)};
`;

const ChangeCard = styled(Box)`
  display: flex;
  gap: ${({ theme }) => theme.spacing(2)};
`;

type Props = {
  change: BranchMergeChangeModel;
  merge: BranchMergeModel;
  showMergedColumn: boolean;
  selectionDisabled: boolean;
  showAll: boolean;
  onToggleShowAll: () => void;
  onResolve?: (
    conflict: BranchMergeConflictModel,
    resolution: 'SOURCE' | 'TARGET'
  ) => void;
  onSetExcluded?: (change: BranchMergeChangeModel, excluded: boolean) => void;
};

export const ChangeRow = ({
  change,
  merge,
  showMergedColumn,
  selectionDisabled,
  showAll,
  onToggleShowAll,
  onResolve,
  onSetExcluded,
}: Props) => {
  const { t } = useTranslate();
  const sourceKey = change.sourceKey;
  const mergedKey = change.mergedKey;
  const targetKey = change.targetKey;
  const isConflict = change.type === 'CONFLICT';
  const isModification = change.type === 'UPDATE';
  const isAddition = change.type === 'ADD';
  const isDeletion = change.type === 'DELETE';
  const showThreeColumns = showMergedColumn && (isConflict || isModification);
  const showTwoColumns = isAddition || isDeletion;
  const acceptedSource = change.resolution === 'SOURCE';
  const acceptedTarget = change.resolution === 'TARGET';
  const toggleLabels = {
    showAll: t('branch_merge_show_translations'),
    showLess: t('branch_merge_hide_translations'),
  };
  const changedTranslations = change.changedTranslations ?? [];

  const includeCheckbox = (
    <Checkbox
      data-cy="project-branch-merge-change-include"
      sx={{ p: 0, my: -0.5 }}
      checked={!change.excluded}
      disabled={selectionDisabled}
      onChange={(e) => onSetExcluded?.(change, !e.target.checked)}
    />
  );
  const additionPlaceholder = (
    <PlaceholderKeyPanel text={t('branch_merge_placeholder_add')} />
  );
  const deletionPlaceholder = (
    <PlaceholderKeyPanel text={t('branch_merge_placeholder_del')} />
  );
  const unresolvedMergedPlaceholder = (
    <PlaceholderKeyPanel text={t('branch_merge_placeholder_merged')} />
  );

  let leftPanel: JSX.Element | null = null;
  let middlePanel: JSX.Element | null = null;
  let rightPanel: JSX.Element | null = null;

  if (isConflict || isModification) {
    leftPanel = sourceKey ? (
      <ConflictKeyPanel
        keyData={sourceKey}
        headerStart={includeCheckbox}
        accepted={isConflict ? acceptedSource : undefined}
        changedTranslations={changedTranslations}
        showAll={showAll}
        onToggleShowAll={onToggleShowAll}
        disabled={selectionDisabled}
        onAccept={
          isConflict && merge.mergedAt == null && onResolve
            ? () => onResolve(change as BranchMergeConflictModel, 'SOURCE')
            : undefined
        }
      />
    ) : null;

    middlePanel = mergedKey ? (
      <SingleKeyPanel
        keyData={mergedKey}
        changedTranslations={changedTranslations}
        showAll={showAll}
        onToggleShowAll={onToggleShowAll}
      />
    ) : (
      unresolvedMergedPlaceholder
    );

    rightPanel = targetKey ? (
      <ConflictKeyPanel
        keyData={targetKey}
        accepted={isConflict ? acceptedTarget : undefined}
        changedTranslations={changedTranslations}
        showAll={showAll}
        onToggleShowAll={onToggleShowAll}
        disabled={selectionDisabled}
        onAccept={
          isConflict && merge.mergedAt == null && onResolve
            ? () => onResolve(change as BranchMergeConflictModel, 'TARGET')
            : undefined
        }
      />
    ) : null;
  } else if (isAddition) {
    leftPanel = sourceKey ? (
      <SingleKeyPanel
        keyData={sourceKey}
        headerStart={includeCheckbox}
        showAll={showAll}
        onToggleShowAll={onToggleShowAll}
        hideAllWhenFalse
        toggleLabels={toggleLabels}
        variant="added"
      />
    ) : (
      <PlaceholderKeyPanel
        text={t('branch_merge_placeholder_add')}
        headerStart={includeCheckbox}
      />
    );
    rightPanel = additionPlaceholder;
  } else if (isDeletion) {
    leftPanel = (
      <PlaceholderKeyPanel
        text={t('branch_merge_placeholder_del')}
        headerStart={includeCheckbox}
      />
    );
    rightPanel = targetKey ? (
      <SingleKeyPanel
        keyData={targetKey}
        showAll={showAll}
        onToggleShowAll={onToggleShowAll}
        hideAllWhenFalse
        toggleLabels={toggleLabels}
        variant="deleted"
      />
    ) : (
      deletionPlaceholder
    );
  }

  return (
    <ChangeCard
      data-cy="project-branch-merge-change"
      data-cy-excluded={String(change.excluded)}
      data-cy-key-name={(sourceKey ?? targetKey)?.keyName}
    >
      <Box flex={1} minWidth={0} sx={{ opacity: change.excluded ? 0.5 : 1 }}>
        {showThreeColumns ? (
          <ConflictColumns>
            {leftPanel}
            {middlePanel}
            {rightPanel}
          </ConflictColumns>
        ) : showTwoColumns ? (
          <ConflictColumns>
            {leftPanel}
            {rightPanel}
          </ConflictColumns>
        ) : (
          <SingleKeyPanel
            keyData={(sourceKey || targetKey)!}
            headerStart={includeCheckbox}
          />
        )}
      </Box>
    </ChangeCard>
  );
};
