import clsx from 'clsx';
import { styled } from '@mui/material';

import { useTranslationCell } from '../useTranslationCell';
import { TranslationVisual } from '../translationVisual/TranslationVisual';
import { ControlsTranslation } from '../cell/ControlsTranslation';
import { CopyVariantButton } from 'tg.views/projects/translations/cell/CopyVariantButton';
import { useTolgeeFormat } from 'tg.views/projects/translations/translationVisual/useTolgeeFormat';
import { TranslationLanguage } from './TranslationLanguage';
import { AiPlaygroundPreview } from '../translationVisual/AiPlaygroundPreview';
import { TranslationLabels } from 'tg.views/projects/translations/TranslationsList/TranslationLabels';
import { SuggestionsFirst } from '../Suggestions/SuggestionsFirst';
import {
  AiReviewPlaygroundResult,
  useQaChecksEnabled,
  useQaDisabledLanguageIds,
} from 'tg.ee';
import { getFirstPluralVariantWithQaIssues } from 'tg.fixtures/qaUtils';
import { useTranslationsSelector } from '../context/TranslationsContext';
import { DocumentBlockLabel } from '../DocumentBlockLabel';

const StyledContainer = styled('div')`
  display: grid;
  grid-template-columns: auto 1fr auto;
  grid-template-rows: auto 1fr auto;
  grid-template-areas:
    'language labels controls-t'
    'translation translation translation'
    'controls-b controls-b controls-b';
  gap: 0 6px;

  &.documentSource {
    grid-template-columns: auto 1fr auto auto;
    grid-template-areas:
      'language labels block controls-t'
      'translation translation translation translation'
      'controls-b controls-b controls-b controls-b';
  }

  .block {
    grid-area: block;
    padding-top: 14px;
  }

  .language {
    align-self: start;
    padding: 12px 2px 4px 16px;
  }

  .labels {
    padding: 6px 0 0 0;
    min-width: 0;
  }

  .controls-t {
    padding-right: 6px;
    padding-top: 12px;
    grid-area: controls-t;
    justify-self: end;
  }

  .controls-b {
    padding: 0px 12px 4px 12px;
    grid-area: controls-b;
  }
`;

const StyledTranslation = styled('div')`
  display: grid;
  grid-auto-rows: max-content;
  grid-area: translation;
  min-height: 23px;
  margin: 0px 12px 16px 16px;
  position: relative;
  gap: 8px;
`;

type Props = {
  colIndex?: number;
  width?: number | string;
  active: boolean;
  lastFocusable: boolean;
  className?: string;
  tools: ReturnType<typeof useTranslationCell>;
  readonly?: boolean;
};

export const TranslationRead: React.FC<React.PropsWithChildren<Props>> = ({
  width,
  active,
  lastFocusable,
  className,
  tools,
  readonly,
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
    cellClickable,
    controlsEnabled,
    setAssignedTaskState,
    aiPlaygroundData,
    aiPlaygroundEnabled,
    disabled,
    addLabel,
    removeLabel,
  } = tools;

  const documentSource = useTranslationsSelector(
    (c) =>
      c.documentId !== undefined &&
      c.translationsLanguages?.[0] === language.tag
  );
  const qaChecksEnabled = useQaChecksEnabled();
  const qaDisabledLanguageIds = useQaDisabledLanguageIds();
  const languageQaEnabled =
    qaChecksEnabled && !qaDisabledLanguageIds.has(language.id);

  const controlsShown = !readonly && !aiPlaygroundEnabled;
  const hasPluralForms = Boolean(
    useTolgeeFormat(translation?.text, keyData.keyIsPlural).parameter
  );

  const toggleEdit = () => (isEditing ? handleClose() : handleOpen());

  const state = translation?.state || 'UNTRANSLATED';

  return (
    <StyledContainer
      className={clsx(className, documentSource && 'documentSource')}
      data-cy="translations-table-cell"
      data-cy-language={language.tag}
      data-cy-key={keyData.keyName}
      onClick={cellClickable ? toggleEdit : undefined}
    >
      <TranslationLanguage
        language={language}
        keyData={keyData}
        className="language"
        inactive
        selectable={documentSource}
      />
      {documentSource && (
        <DocumentBlockLabel
          className="block"
          type={keyData.keyDescription}
          position={
            keyData.documentPosition === undefined
              ? undefined
              : keyData.documentPosition + 1
          }
        />
      )}

      <TranslationLabels
        labels={translation?.labels}
        className="labels"
        onSelect={!readonly ? (label) => addLabel(label.id) : undefined}
        onDelete={!readonly ? (labelId) => removeLabel(labelId) : undefined}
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
          tasks={keyData.tasks?.filter((t) => t.languageTag === language.tag)}
          onTaskStateChange={setAssignedTaskState}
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
          className="controls-t"
        />
      )}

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
        {Boolean(translation?.suggestions?.length) && (
          <SuggestionsFirst
            suggestions={translation?.suggestions ?? []}
            count={translation?.activeSuggestionCount ?? 0}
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
    </StyledContainer>
  );
};
