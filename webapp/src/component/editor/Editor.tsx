import { RefObject, useEffect, useMemo, useRef } from 'react';
import { minimalSetup } from 'codemirror';
import { Compartment, EditorState, Prec, Extension } from '@codemirror/state';
import { EditorView, ViewUpdate, keymap, KeyBinding } from '@codemirror/view';
import { styled, useTheme } from '@mui/material';
import {
  tolgeeSyntax,
  PlaceholderPlugin,
  TolgeeHighlight,
  htmlIsolatesPlugin,
  generatePlaceholdersStyle,
  KeyNamePlugin,
  generateKeyNameStyle,
  InvisibleCharactersPlugin,
  invisibleCharactersTooltip,
  generateInvisibleCharactersStyle,
} from '@tginternal/editor';

import { Direction } from 'tg.fixtures/getLanguageDirection';
import { isExternalValue } from 'tg.component/editor/utils/externalValueSync';
import { useScrollMargins } from 'tg.hooks/useScrollMargins';
import { visibleKeyNameSpacesPlugin } from './utils/codemirrorVisibleWhitespace';
import { useInvisibleCharacterLabel } from 'tg.component/InvisibleCharacter';

const StyledEditor = styled('div')`
  font-size: 14px;
  display: grid;

  & .cm-editor {
    outline: none;
  }

  & .cm-selectionBackground {
    background: ${({ theme }) =>
      theme.palette.mode === 'dark'
        ? theme.palette.emphasis[400]
        : theme.palette.emphasis[200]} !important;
  }

  & .cm-line {
    font-size: 15px;
    font-family: ${({ theme }) => theme.typography.fontFamily};
    padding: 0px 1px;
  }

  & .cm-content {
    padding: 0px;
  }

  & .cm-cursor {
    border-color: ${({ theme }) => theme.palette.text.primary};
  }

  & .cm-tooltip {
    font-size: 12px;
    box-shadow: 1px 1px 6px rgba(0, 0, 0, 0.25);
    border-radius: 11px;
    border: none;
    color: ${({ theme }) => theme.palette.tooltip.text};
    background-color: ${({ theme }) => theme.palette.tooltip.background};
    padding: 4px 8px;
    margin-top: 4px;
  }

  & .cm-keyname-space-indicator {
    background-color: ${({ theme }) => theme.palette.label.lightBlue};
    border-radius: 2px;
  }
`;

export type EditorProps = {
  value: string;
  onChange?: (val: string) => void;
  background?: string;
  mode: 'placeholders' | 'syntax' | 'plain' | 'keyName';
  autofocus?: boolean;
  minHeight?: number | string;
  onBlur?: () => void;
  onFocus?: () => void;
  shortcuts?: KeyBinding[];
  scrollMargins?: Parameters<typeof useScrollMargins>[0];
  autoScrollIntoView?: boolean;
  direction?: Direction;
  locale?: string;
  editorRef?: React.RefObject<EditorView | null>;
  examplePluralNum?: number;
  nested?: boolean;
  extensions?: Extension[];
};

function useRefGroup<T>(value: T): RefObject<T> {
  const refObject = useRef(value);
  refObject.current = value;
  return refObject;
}

export const Editor: React.FC<React.PropsWithChildren<EditorProps>> = ({
  value,
  onChange,
  onFocus,
  onBlur,
  mode,
  autofocus,
  shortcuts,
  minHeight,
  direction,
  locale,
  editorRef,
  examplePluralNum,
  nested,
  extensions,
}) => {
  const ref = useRef<HTMLDivElement>(null);
  const editor = useRef<EditorView>();
  const emittedValues = useRef(new Set<string>());
  const placeholders = useRef<Compartment>(new Compartment());
  const editorTheme = useRef<Compartment>(new Compartment());
  const isolates = useRef<Compartment>(new Compartment());
  const keyBindings = useRef(shortcuts);
  const theme = useTheme();
  const callbacksRef = useRefGroup({
    onChange,
    onFocus,
    onBlur,
  });
  const invisibleCharacterLabelRef = useRefGroup(useInvisibleCharacterLabel());
  const languageCompartment = useRef<Compartment>(new Compartment());

  const StyledEditorWrapper = useMemo(() => {
    // Compose both placeholder and keyName styles unconditionally — switching
    // the wrapper based on `mode` would unmount the styled component on every
    // mode change and tear down the underlying CodeMirror EditorView with it,
    // breaking any test or interaction that toggles modes mid-edit.
    const withPlaceholders = generatePlaceholdersStyle({
      styled,
      colors: theme.palette.placeholders,
      component: StyledEditor,
    });
    const withKeyName = generateKeyNameStyle({
      styled,
      colors: theme.palette.placeholders.variant,
      component: withPlaceholders,
    });
    return generateInvisibleCharactersStyle({
      styled,
      colors: {
        nonBreakingSpaceBackground: theme.palette.label.lightBlue,
        zeroWidthMarker: theme.palette.label.orange,
      },
      component: withKeyName,
    });
  }, [theme.palette.placeholders, theme.palette.label]);

  keyBindings.current = shortcuts;

  useEffect(() => {
    const shortcutsUptoDate = shortcuts?.map((value, i) => {
      return {
        ...value,
        run: (val: EditorView) => keyBindings.current?.[i].run?.(val) ?? false,
      };
    });

    const instance = new EditorView({
      parent: ref.current!,
      state: EditorState.create({
        doc: value,
        extensions: [
          minimalSetup,
          Prec.highest(keymap.of(shortcutsUptoDate ?? [])),
          EditorView.lineWrapping,
          InvisibleCharactersPlugin(),
          invisibleCharactersTooltip(
            (char) => invisibleCharacterLabelRef.current?.(char) ?? ''
          ),
          EditorView.updateListener.of((v: ViewUpdate) => {
            if (v.focusChanged) {
              if (v.view.hasFocus) {
                callbacksRef.current?.onFocus?.();
              } else {
                callbacksRef.current?.onBlur?.();
              }
            }
            if (v.docChanged) {
              const doc = v.state.doc.toString();
              // The value before the edit was never emitted on the first edit,
              // and the parent can still re-render carrying it.
              emittedValues.current.add(v.startState.doc.toString());
              emittedValues.current.add(doc);
              callbacksRef.current?.onChange?.(doc);
            }
          }),
          EditorView.contentAttributes.of({
            spellcheck: 'true',
            dir: direction || 'ltr',
            lang: locale || '',
          }),
          languageCompartment.current.of([]),
          editorTheme.current.of([]),
          placeholders.current.of([]),
          isolates.current.of([]),
          direction === 'rtl' ? htmlIsolatesPlugin : [],
          extensions ?? [],
        ],
      }),
    });

    if (autofocus) {
      instance.focus();
    }

    editor.current = instance;
  }, [theme.palette.mode]);

  useEffect(() => {
    const placeholderPlugins: Extension[] = [];
    switch (mode) {
      case 'placeholders':
        placeholderPlugins.push(
          PlaceholderPlugin({
            examplePluralNum,
            nested: Boolean(nested),
            tooltips: true,
          })
        );
        break;
      case 'keyName':
        placeholderPlugins.push(KeyNamePlugin(), visibleKeyNameSpacesPlugin());
        break;
    }
    const syntaxPlugins =
      mode === 'plain' || mode === 'keyName'
        ? []
        : [tolgeeSyntax(Boolean(nested))];
    editor.current?.dispatch({
      selection: editor.current.state.selection,
      effects: [
        placeholders.current?.reconfigure(placeholderPlugins),
        languageCompartment.current.reconfigure(syntaxPlugins),
      ],
    });
  }, [mode, nested, examplePluralNum]);

  useEffect(() => {
    const state = editor.current?.state;
    if (!state) {
      return;
    }
    const editorValue = state.doc.toString();
    if (isExternalValue(value, editorValue, emittedValues.current)) {
      const text = state.toText(value || '');
      const transaction = state.update({
        changes: { from: 0, to: state.doc.length, insert: text },
        selection: { anchor: text.length },
      });
      editor.current?.update([transaction]);
      emittedValues.current.clear();
    } else if (editorValue === value) {
      emittedValues.current.clear();
    }
  }, [value]);

  useEffect(() => {
    editor.current?.dispatch({
      effects: editorTheme.current?.reconfigure([
        TolgeeHighlight(theme.palette.editor),
      ]),
    });
  }, [theme.palette.mode]);

  useEffect(() => {
    // set cursor to the end of document
    const length = editor.current!.state.doc.length;
    editor.current!.dispatch({ selection: { anchor: length } });

    return () => {
      editor.current!.destroy();
    };
  }, []);

  useEffect(() => {
    if (editorRef) {
      // @ts-ignore
      editorRef.current = editor.current;
    }
  });

  return (
    <StyledEditorWrapper
      data-cy="global-editor"
      ref={ref}
      key={theme.palette.mode}
      dir={direction}
      style={{
        minHeight,
        direction,
      }}
    />
  );
};
