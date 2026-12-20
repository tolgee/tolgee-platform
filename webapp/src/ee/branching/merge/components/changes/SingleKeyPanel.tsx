import { FC, ReactNode } from 'react';
import clsx from 'clsx';
import {
  KeyFooterToggle,
  KeyHeader,
  KeyPanel,
  KeyWrapper,
} from 'tg.ee.module/branching/merge/components/changes/KeyPanelBase';
import { KeyTranslations } from 'tg.ee.module/branching/merge/components/changes/KeyTranslations';
import { MergeKeyHeader } from 'tg.ee.module/branching/merge/components/changes/MergeKeyHeader';
import { BranchMergeKeyModel } from 'tg.ee.module/branching/merge/types';

type Props = {
  keyData: BranchMergeKeyModel;
  changedTranslations?: string[];
  showAll?: boolean;
  onToggleShowAll?: () => void;
  hideAllWhenFalse?: boolean;
  variant?: 'added' | 'deleted';
  headerStart?: ReactNode;
  toggleLabels?: {
    showAll: string;
    showLess: string;
  };
};

export const SingleKeyPanel: FC<React.PropsWithChildren<Props>> = ({
  keyData,
  changedTranslations,
  showAll,
  onToggleShowAll,
  hideAllWhenFalse,
  variant,
  headerStart,
  toggleLabels,
}) => (
  <KeyWrapper className={clsx(variant)}>
    <KeyPanel>
      <KeyHeader>
        <MergeKeyHeader
          data={keyData}
          variant={variant}
          headerStart={headerStart}
        />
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
