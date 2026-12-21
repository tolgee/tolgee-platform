import { EditorState } from '@codemirror/state';
import { EditorView } from '@codemirror/view';
import { afterEach, describe, expect, it } from 'vitest';

import {
  createRepeatSkippingInsert,
  insertAtSelection,
} from 'tg.component/editor/utils/insertAtSelection';

const views: EditorView[] = [];

const createView = (
  doc: string,
  selection: { anchor: number; head?: number },
  rtl = false
) => {
  const view = new EditorView({
    parent: document.body,
    state: EditorState.create({
      doc,
      selection,
      extensions: rtl
        ? [EditorView.contentAttributes.of({ dir: 'rtl', lang: 'ar' })]
        : [],
    }),
  });
  views.push(view);
  return view;
};

const moveCursor = (view: EditorView, position: number) =>
  view.dispatch({ selection: { anchor: position } });

afterEach(() => {
  views.splice(0).forEach((view) => view.destroy());
});

describe('insertAtSelection', () => {
  it('inserts at a mid-text cursor and moves the cursor after the insert', () => {
    const view = createView('Hello world', { anchor: 5 });

    insertAtSelection(view, 'X');

    expect(view.state.doc.toString()).toBe('HelloX world');
    expect(view.state.selection.main.head).toBe(6);
  });

  it('replaces the selection', () => {
    const view = createView('Hello world', { anchor: 6, head: 11 });

    insertAtSelection(view, 'there');

    expect(view.state.doc.toString()).toBe('Hello there');
  });

  it('inserts at the logical cursor in an RTL editor', () => {
    const view = createView('مرحبا عالم', { anchor: 5 }, true);

    insertAtSelection(view, 'Term');

    expect(view.state.doc.toString()).toBe('مرحباTerm عالم');
  });
});

describe('createRepeatSkippingInsert', () => {
  it('ignores a repeat while the text and cursor are unchanged', () => {
    const view = createView('Hello', { anchor: 5 });
    const insert = createRepeatSkippingInsert();

    expect(insert(view, ' Term')).toBe(true);
    expect(insert(view, ' Term')).toBe(false);

    expect(view.state.doc.toString()).toBe('Hello Term');
  });

  it('inserts again after a cursor move', () => {
    const view = createView('Hello', { anchor: 5 });
    const insert = createRepeatSkippingInsert();

    insert(view, 'X');
    moveCursor(view, 0);
    insert(view, 'X');

    expect(view.state.doc.toString()).toBe('XHelloX');
  });

  it('inserts again after the cursor moves away and back', () => {
    const view = createView('Hello', { anchor: 5 });
    const insert = createRepeatSkippingInsert();

    insert(view, 'X');
    moveCursor(view, 0);
    moveCursor(view, 6);

    expect(insert(view, 'X')).toBe(true);
    expect(view.state.doc.toString()).toBe('HelloXX');
  });

  it('inserts again after typing', () => {
    const view = createView('Hello', { anchor: 5 });
    const insert = createRepeatSkippingInsert();

    insert(view, 'X');
    insertAtSelection(view, ' ');
    insert(view, 'X');

    expect(view.state.doc.toString()).toBe('HelloX X');
  });

  it('inserts a different text immediately', () => {
    const view = createView('Hello', { anchor: 5 });
    const insert = createRepeatSkippingInsert();

    insert(view, 'X');
    insert(view, 'Y');

    expect(view.state.doc.toString()).toBe('HelloXY');
  });

  it('inserts into another editor with the same text and cursor', () => {
    const first = createView('', { anchor: 0 });
    const second = createView('X', { anchor: 1 });
    const insert = createRepeatSkippingInsert();

    insert(first, 'X');

    expect(insert(second, 'X')).toBe(true);
    expect(second.state.doc.toString()).toBe('XX');
  });
});
