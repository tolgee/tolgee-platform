import { EditorSelection, Text } from '@codemirror/state';
import { EditorView } from '@codemirror/view';

export const insertAtSelection = (view: EditorView, text: string) => {
  view.dispatch(view.state.replaceSelection(text));
  view.focus();
};

export const createRepeatSkippingInsert = () => {
  let last: {
    view: EditorView;
    text: string;
    doc: Text;
    selection: EditorSelection;
  } | null = null;

  return (view: EditorView, text: string) => {
    const { doc, selection } = view.state;
    if (
      last?.view === view &&
      last.text === text &&
      doc === last.doc &&
      selection === last.selection
    ) {
      return false;
    }
    insertAtSelection(view, text);
    last = {
      view,
      text,
      doc: view.state.doc,
      selection: view.state.selection,
    };
    return true;
  };
};
