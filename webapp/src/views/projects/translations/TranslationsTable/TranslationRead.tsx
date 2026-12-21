import clsx from 'clsx';
import { styled } from '@mui/material';

import { useTranslationCell } from '../useTranslationCell';
import { TranslationVisual } from '../translationVisual/TranslationVisual';
import { ControlsTranslation } from '../cell/ControlsTranslation';
import { CopyVariantButton } from 'tg.views/projects/translations/cell/CopyVariantButton';
import { useTolgeeFormat } from 'tg.views/projects/translations/translationVisual/useTolgeeFormat';
import { TranslationFlags } from '../cell/TranslationFlags';
import { AiPlaygroundPreview } from '../translationVisual/AiPlaygroundPreview';
import { TranslationLabels } from 'tg.views/projects/translations/TranslationsList/TranslationLabels';
import { SuggestionsFirst } from '../Suggestions/SuggestionsFirst';
import {
  AiReviewPlaygroundResult,
  useQaChecksEnabled,
  useQaDisabledLanguageIds,
} from 'tg.ee';
import { getFirstPluralVariantWithQaIssues } from 'tg.fixtures/qaUtils';

const StyledContainer = styled('div')`
  display: grid;
  grid-template-columns: auto 1fr;
  grid-template-rows: 1fr auto;
  grid-template-areas:
    'translation translation translation '
    'flags       labels      controls  ';

  .flags {
    padding: 0 8px 1px 4px;
    grid-area: flags;
    display: flex;
    align-items: center;
    & > div:first-child {
      margin-left: 2px;
    }
  }

  .labels {
    padding: 0 0 3px 0;
    min-width: 0;
  }

  .controls {
    padding: 12px 12px 12px 12px;
    grid-area: controls;
    justify-self: end;
  }
`;

const StyledTranslation = styled('div')`
  display: grid;
  grid-auto-rows: max-content;
  grid-area: translation;
  min-height: 23px;
  margin: 8px 12px 0px 16px;
  position: relative;
  gap: 8px;
  align-content: start;
`;

type Props = {
  colIndex?: number;
  width?: number | string;
  active: boolean;
  lastFocusable: boolean;
  className?: string;
  tools: ReturnType<typeof useTranslationCell>;
};

export const TranslationRead: React.FC<React.PropsWithChildren<Props>> = ({
  width,
  active,
  lastFocusable,
  className,
  tools,
}) => {
  const {
    isEditing,
    isEditingRow,
    editingLanguageTag,
    handleOpen,
    handleClose,
    setState: handleStateChange,
    translation,
    language,
    canChangeState,
    keyData,
    setAssignedTaskState,
    aiPlaygroundEnabled,
    aiPlaygroundData,
    cellClickable,
    controlsEnabled,
    addLabel,
    removeLabel,
  } = tools;

  const qaChecksEnabled = useQaChecksEnabled();
  const qaDisabledLanguageIds = useQaDisabledLanguageIds();
  const languageQaEnabled =
    qaChecksEnabled && !qaDisabledLanguageIds.has(language.id);

  const controlsShown = !aiPlaygroundEnabled;
  const hasPluralForms = Boolean(
    useTolgeeFormat(translation?.text, keyData.keyIsPlural).parameter
  );

  const toggleEdit = () => (isEditing ? handleClose() : handleOpen());

  const state = translation?.state || 'UNTRANSLATED';

  const disabled = state === 'DISABLED';

  return (
    <StyledContainer
      className={clsx(className)}
      data-cy="translations-table-cell"
      data-cy-language={language.tag}
      data-cy-key={keyData.keyName}
      onClick={cellClickable ? toggleEdit : undefined}
    >
      <StyledTranslation>
        <TranslationVisual
          width={width}
          text={translation?.text}
          locale={language.tag}
          targetLocale={editingLanguageTag}
          disabled={disabled}
          showHighlights={isEditingRow && language.base}
          maxLines={isEditingRow && language.base ? 0 : undefined}
          isPlural={keyData.keyIsPlural}
          qaIssues={languageQaEnabled ? translation?.qaIssues : undefined}
          translationId={translation?.id}
          variantAction={
            controlsShown
              ? (variantProps) =>
                  active && <CopyVariantButton {...variantProps} />
              : undefined
          }
        />
        {Boolean(translation?.totalSuggestionCount) && (
          <SuggestionsFirst
            suggestions={translation!.suggestions ?? []}
            count={translation!.activeSuggestionCount}
            isPlural={keyData.keyIsPlural}
            locale={language.tag}
            onShowAll={cellClickable ? () => handleOpen() : undefined}
          />
        )}
        {aiPlaygroundData && (
          <AiPlaygroundPreview tooltip={aiPlaygroundData.contextDescription}>
            {aiPlaygroundData.score != null ? (
              <AiReviewPlaygroundResult
                score={aiPlaygroundData.score}
                issues={aiPlaygroundData.issues}
              />
            ) : (
              <TranslationVisual
                text={aiPlaygroundData.translation}
                isPlural={keyData.keyIsPlural}
                locale={language.tag}
                maxLines={3}
                extraPadding={false}
              />
            )}
          </AiPlaygroundPreview>
        )}
      </StyledTranslation>
      <TranslationFlags
        className="flags"
        keyData={keyData}
        lang={language.tag}
      />
      <TranslationLabels
        labels={translation?.labels}
        className="labels"
        onSelect={(label) => addLabel(label.id)}
        onDelete={(labelId) => removeLabel(labelId)}
      />
      {controlsShown && (
        <ControlsTranslation
          onEdit={() => handleOpen()}
          onComments={() => handleOpen('comments')}
          onQaIssues={() =>
            handleOpen(
              'qa_checks',
              keyData.keyIsPlural
                ? getFirstPluralVariantWithQaIssues(
                    translation?.qaIssues,
                    language.tag
                  )
                : undefined
            )
          }
          commentsCount={translation?.commentCount}
          unresolvedCommentCount={translation?.unresolvedCommentCount}
          qaIssueCount={translation?.qaIssueCount}
          qaChecksStale={translation?.qaChecksStale}
          aiReview={translation?.aiReview}
          translationId={translation?.id}
          stateChangeEnabled={canChangeState}
          editEnabled={controlsEnabled}
          state={state}
          copyableText={hasPluralForms ? undefined : translation?.text}
          onStateChange={handleStateChange}
          active={active}
          lastFocusable={lastFocusable}
          className="controls"
          tasks={keyData.tasks?.filter((t) => t.languageTag === language.tag)}
          onTaskStateChange={setAssignedTaskState}
        />
      )}
    </StyledContainer>
  );
};
