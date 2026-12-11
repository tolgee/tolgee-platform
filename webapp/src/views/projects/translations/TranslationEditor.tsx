import { useEffect } from 'react';
import { EditorView } from 'codemirror';
import { PluralEditor } from './translationVisual/PluralEditor';
import { useTranslationCell } from './useTranslationCell';
import { getEditorActions } from './cell/editorMainActions/getEditorActions';
import { useProject } from 'tg.hooks/useProject';
import { useTranslationsActions } from 'tg.views/projects/translations/context/TranslationsContext';

type Props = {
  mode: 'placeholders' | 'syntax';
  tools: ReturnType<typeof useTranslationCell>;
  editorRef: React.RefObject<EditorView>;
  maxCharLimit?: number | null;
};

export const TranslationEditor = ({
  mode,
  tools,
  editorRef,
  maxCharLimit,
}: Props) => {
  const {
    editVal,
    language,
    setState,
    setVariant,
    setEditValue,
    handleSave,
    handleClose,
    handleInsertBase,
    baseValue,
    translation,
    prefilteredTask,
    tasks,
  } = tools;

  const project = useProject();
  const { setActiveEditor, clearActiveEditor } = useTranslationsActions();

  useEffect(() => {
    setActiveEditor(editorRef);
    return () => clearActiveEditor(editorRef);
  }, [editorRef]);

  const primaryAction = getEditorActions({
    onSave: handleSave,
    translation,
    currentTask: prefilteredTask?.number,
    tasks,
    languageId: language.id,
    project,
    value: editVal?.value,
  })?.[0]?.action;

  return (
    <PluralEditor
      locale={language.tag}
      value={editVal!.value}
      onChange={setEditValue}
      activeVariant={editVal!.activeVariant}
      onActiveVariantChange={setVariant}
      autofocus={editVal?.mode !== 'comments'}
      activeEditorRef={editorRef}
      mode={mode}
      baseValue={baseValue}
      maxCharLimit={maxCharLimit}
      editorProps={{
        shortcuts: [
          { key: 'Escape', run: () => (handleClose(true), true) },
          { key: `Mod-e`, run: () => (setState(), true) },
          {
            key: 'Mod-Enter',
            run: () => (primaryAction?.({ after: 'EDIT_NEXT' }), true),
          },
          { key: 'Enter', run: () => (primaryAction?.({}), true) },
          {
            key: 'Mod-Insert',
            mac: 'Cmd-Shift-s',
            run: () => (!language.base && handleInsertBase(), true),
          },
        ],
      }}
    />
  );
};
