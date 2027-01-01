import { Button, Chip } from '@mui/material';
import clsx from 'clsx';
import { FC, ReactNode } from 'react';
import { T } from '@tolgee/react';
import { BranchMergeKeyModel } from 'tg.ee.module/branching/merge/types';
import {
  AcceptButton,
  KeyFooterToggle,
  KeyHeader,
  KeyPanel,
  KeyWrapper,
} from 'tg.ee.module/branching/merge/components/changes/KeyPanelBase';
import { KeyTranslations } from 'tg.ee.module/branching/merge/components/changes/KeyTranslations';
import { MergeKeyHeader } from 'tg.ee.module/branching/merge/components/changes/MergeKeyHeader';

type ConflictPanelProps = {
  keyData: BranchMergeKeyModel;
  accepted?: boolean;
  onAccept?: () => void;
  disabled?: boolean;
  changedTranslations?: string[];
  showAll?: boolean;
  onToggleShowAll?: () => void;
  hideAllWhenFalse?: boolean;
  headerStart?: ReactNode;
  toggleLabels?: {
    showAll: string;
    showLess: string;
  };
};

export const ConflictKeyPanel: FC<
  React.PropsWithChildren<ConflictPanelProps>
> = ({
  keyData,
  accepted,
  onAccept,
  disabled,
  changedTranslations,
  showAll,
  onToggleShowAll,
  hideAllWhenFalse,
  headerStart,
  toggleLabels,
}) => (
  <KeyWrapper className={clsx({ accepted })}>
    <KeyPanel>
      <KeyHeader className={clsx({ accepted })}>
        <MergeKeyHeader data={keyData} headerStart={headerStart} />
        <AcceptButton>
          {accepted ? (
            <Chip
              size="small"
              color="success"
              label={<T keyName="branch_merges_conflict_accepted" />}
            />
          ) : onAccept ? (
            <Button
              size="small"
              variant="outlined"
              onClick={onAccept}
              disabled={disabled}
              data-cy="project-branch-merge-accept"
            >
              <T keyName="branch_merges_accept" />
            </Button>
          ) : null}
        </AcceptButton>
      </KeyHeader>
      <KeyTranslations
        keyData={keyData}
        changedTranslations={changedTranslations}
        showAll={showAll}
        hideAllWhenFalse={hideAllWhenFalse}
      />
    </KeyPanel>
    {onToggleShowAll && (
      <KeyFooterToggle
        showAll={showAll}
        onToggleShowAll={onToggleShowAll}
        toggleLabels={toggleLabels}
      />
    )}
  </KeyWrapper>
);
