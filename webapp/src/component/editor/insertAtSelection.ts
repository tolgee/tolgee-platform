import { EditorSelection, Text } from '@codemirror/state';
import { EditorView } from '@codemirror/view';

export const insertAtSelection = (view: EditorView, text: string) => {
  view.dispatch(
    view.state.changeByRange((range) => ({
      changes: { from: range.from, to: range.to, insert: text },
      range: EditorSelection.cursor(range.from + text.length),
    }))
  );
  view.focus();
};

export const createInsertGuard = () => {
  let last: { text: string; doc: Text; selection: EditorSelection } | null =
    null;

  return (view: EditorView, text: string) => {
    const { doc, selection } = view.state;
    if (
      last?.text === text &&
      doc.eq(last.doc) &&
      selection.eq(last.selection)
    ) {
      return false;
    }
    insertAtSelection(view, text);
    last = {
      text,
      doc: view.state.doc,
      selection: view.state.selection,
    };
    return true;
  };
};
