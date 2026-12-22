import { useRef, useState } from 'react';
import { Box, IconButton, Tooltip, styled } from '@mui/material';
import { Placeholder } from '@tginternal/editor';
import { useTranslate } from '@tolgee/react';
import { HelpCircle } from '@untitled-ui/icons-react';
import {
  AiReviewCellButton,
  getAiReviewCellVisibility,
  TaskInfoMessage,
  useAiReviewFeatureEnabled,
} from 'tg.ee';
import { ControlsEditorMain } from '../cell/editorMainActions/ControlsEditorMain';
import { ControlsEditorSmall } from '../cell/ControlsEditorSmall';
import { useTranslationsSelector } from '../context/TranslationsContext';
import { EditorView } from 'codemirror';
import { useTranslationCell } from '../useTranslationCell';
import { useRevealOnMount } from '../cell/useRevealOnMount';
import { TranslationLanguage } from './TranslationLanguage';
import { TranslationEditor } from '../TranslationEditor';
import { MissingPlaceholders } from '../cell/MissingPlaceholders';

import { useMissingPlaceholders } from '../cell/useMissingPlaceholders';
import { useInvalidPlaceholders } from '../cell/useInvalidPlaceholders';
import { TranslationVisual } from '../translationVisual/TranslationVisual';
import { ControlsEditorReadOnly } from '../cell/ControlsEditorReadOnly';
import { useBaseTranslation } from '../useBaseTranslation';
import { TranslationLabels } from 'tg.views/projects/translations/TranslationsList/TranslationLabels';
import { SuggestionsList } from '../Suggestions/SuggestionsList';
import { insertAtSelection } from 'tg.component/editor/utils/insertAtSelection';
import { DocumentBlockLabel } from '../DocumentBlockLabel';

const StyledContainer = styled('div')`
  display: grid;
  grid-template-columns: auto 1fr;
  grid-template-rows: auto 1fr auto;
  grid-template-areas:
    'language    labels      controls-t '
    'editor      editor      editor     '
    'controls-b  controls-b  controls-b '
    'suggestions suggestions suggestions';
  gap: 0 6px;

  &.documentSource {
    grid-template-columns: auto 1fr auto auto;
    grid-template-areas:
      'language    labels      block       controls-t '
      'editor      editor      editor      editor     '
      'controls-b  controls-b  controls-b  controls-b '
      'suggestions suggestions suggestions suggestions';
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

  .editor {
    padding: 0px 12px 12px 16px;
    grid-area: editor;
    display: grid;
  }

  .controls-t {
    grid-area: controls-t;
    justify-self: end;
    padding-right: 10px;
    padding-top: 12px;
  }
  padding-bottom: 4px;
  margin-bottom: 8px;
`;

const StyledBottom = styled(Box)`
  grid-area: controls-b;
  padding: 0px 12px 0px 16px;
  display: grid;
  gap: 8px;
`;

const StyledSuggestions = styled(Box)`
  grid-area: suggestions;
  padding: 12px 12px 0px 16px;
  display: grid;
`;

const StyledControls = styled(Box)`
  display: flex;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px;
  align-items: center;

  .controls-main {
    flex-grow: 1;
    justify-content: end;
  }
`;

type Props = {
  tools: ReturnType<typeof useTranslationCell>;
};

export const TranslationWrite: React.FC<React.PropsWithChildren<Props>> = ({
  tools,
}) => {
  const {
    value,
    keyData,
    translation,
    language,
    canChangeState,
    setState,
    handleSaveWithConfirmation,
    handleClose,
    handleInsertBase,
    editEnabled,
    disabled,
    setAssignedTaskState,
    addLabel,
    removeLabel,
    prefilteredTask,
    tasks,
  } = tools;
  const { t } = useTranslate();
  const editVal = tools.editVal!;
  const state = translation?.state || 'UNTRANSLATED';
  const activeVariant = editVal.activeVariant;

  const [mode, setMode] = useState<'placeholders' | 'syntax'>('placeholders');
  const editorRef = useRef<EditorView>(null);
  const bottomRef = useRef<HTMLDivElement>(null);
  useRevealOnMount(bottomRef);
  const baseLanguage = useTranslationsSelector((c) => c.baseLanguage);
  const documentSource = useTranslationsSelector(
    (c) =>
      c.documentId !== undefined &&
      c.translationsLanguages?.[0] === language.tag
  );
  const nested = Boolean(editVal.value.parameter);

  const baseTranslation = useBaseTranslation(
    activeVariant,
    keyData.translations[baseLanguage]?.text,
    keyData.keyIsPlural
  );

  const missingPlaceholders = useMissingPlaceholders({
    baseTranslation,
    currentTranslation: value,
    nested,
    enabled: baseLanguage !== language.tag,
  });

  const invalidPlaceholders = useInvalidPlaceholders({
    currentTranslation: value,
    nested,
    enabled: editEnabled,
  });

  const aiReviewFeature = useAiReviewFeatureEnabled();
  const displayAiReview =
    aiReviewFeature &&
    getAiReviewCellVisibility(translation?.aiReview) !== 'none';

  const handleModeToggle = () => {
    setMode((mode) => (mode === 'syntax' ? 'placeholders' : 'syntax'));
  };

  const handlePlaceholderClick = (placeholder: Placeholder) => {
    if (editorRef.current) {
      insertAtSelection(editorRef.current, placeholder.normalizedValue || '');
    }
  };

  return (
    <StyledContainer className={documentSource ? 'documentSource' : undefined}>
      <TranslationLanguage
        keyData={keyData}
        language={language}
        className="language"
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
        onSelect={(label) => addLabel(label.id)}
        onDelete={(labelId) => removeLabel(labelId)}
        className="labels"
      />
      <ControlsEditorSmall
        controlsProps={{
          onMouseDown: (e) => e.preventDefault(),
          className: 'controls-t',
        }}
        state={state}
        mode={mode}
        isBaseLanguage={language.base}
        stateChangeEnabled={canChangeState}
        onInsertBase={editEnabled ? handleInsertBase : undefined}
        onStateChange={setState}
        onModeToggle={editEnabled ? handleModeToggle : undefined}
        tasks={keyData.tasks?.filter((t) => t.languageTag === language.tag)}
        onTaskStateChange={setAssignedTaskState}
      >
        {displayAiReview && (
          <AiReviewCellButton
            aiReview={translation!.aiReview!}
            translationId={translation!.id!}
            state={state}
          />
        )}
      </ControlsEditorSmall>
      <Box onMouseDown={(e) => e.preventDefault()} className="editor">
        {editEnabled ? (
          <TranslationEditor
            tools={tools}
            editorRef={editorRef}
            mode={mode}
            maxCharLimit={keyData.keyMaxCharLimit}
          />
        ) : (
          <TranslationVisual
            text={translation?.text || ''}
            locale={language.tag}
            isPlural={keyData.keyIsPlural}
            disabled={disabled}
            showHighlights={language.base}
          />
        )}
      </Box>

      <StyledBottom ref={bottomRef} onMouseDown={(e) => e.preventDefault()}>
        {editEnabled ? (
          <>
            <TaskInfoMessage tasks={tasks} currentTask={prefilteredTask} />
            <StyledControls>
              <Box display="flex" alignItems="center" gap="8px">
                <Tooltip title={t('translation_format_help')}>
                  <IconButton
                    style={{ margin: '-4px -4px -4px -6px' }}
                    target="_blank"
                    rel="noreferrer noopener"
                    href="https://tolgee.io/platform/projects_and_organizations/editing_translations"
                  >
                    <HelpCircle width={20} height={20} />
                  </IconButton>
                </Tooltip>
                <MissingPlaceholders
                  placeholders={missingPlaceholders}
                  invalidPlaceholders={invalidPlaceholders}
                  onPlaceholderClick={handlePlaceholderClick}
                  variant={editVal.value.parameter ? activeVariant : undefined}
                  locale={language.tag}
                />
              </Box>
              <ControlsEditorMain
                className="controls-main"
                onSave={handleSaveWithConfirmation}
                onCancel={() => handleClose(true)}
                tasks={tasks}
                currentTask={prefilteredTask?.number}
                translation={translation}
                languageId={language.id}
                value={editVal.value}
              />
            </StyledControls>
          </>
        ) : (
          <ControlsEditorReadOnly
            className="controls-main"
            onClose={() => handleClose(true)}
          />
        )}
      </StyledBottom>
      {Boolean(translation?.totalSuggestionCount) && (
        <StyledSuggestions>
          <SuggestionsList
            translation={translation!}
            keyId={keyData.keyId}
            isPlural={keyData.keyIsPlural}
            locale={language.tag}
            languageTag={language.tag}
            languageId={language.id}
          />
        </StyledSuggestions>
      )}
    </StyledContainer>
  );
};
