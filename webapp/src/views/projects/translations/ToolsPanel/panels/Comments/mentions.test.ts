import { EditorState } from '@codemirror/state';
import { EditorView } from '@codemirror/view';
import { deleteCharBackward } from '@codemirror/commands';
import { afterEach, describe, expect, it } from 'vitest';

import {
  addMentionNames,
  insertMention,
  mentions,
} from 'tg.views/projects/translations/ToolsPanel/panels/Comments/mentions';

const createView = (doc = '') => {
  const view = new EditorView({
    parent: document.body,
    state: EditorState.create({ doc, extensions: [mentions] }),
  });
  view.dispatch({ selection: { anchor: doc.length } });
  return view;
};

const type = (view: EditorView, text: string) => {
  const head = view.state.selection.main.head;
  view.dispatch({
    changes: { from: head, insert: text },
    selection: { anchor: head + text.length },
  });
};

const widgets = (view: EditorView) =>
  [...view.dom.querySelectorAll('.cm-mention')].map((el) => [
    el.textContent,
    el.getAttribute('data-cy-user-id'),
  ]);

describe('comment mentions', () => {
  let view: EditorView;

  afterEach(() => view.destroy());

  it('stores selected people by id, even with the same name', () => {
    view = createView();
    type(view, 'Hi @Ja');
    insertMention(view, 3, 6, { id: 1, name: 'Jan' });
    type(view, 'and @Ja');
    const head = view.state.selection.main.head;
    insertMention(view, head - 3, head, { id: 2, name: 'Jan' });

    expect(view.state.doc.toString()).toBe('Hi @[user:1] and @[user:2] ');
    expect(widgets(view)).toEqual([
      ['@Jan', '1'],
      ['@Jan', '2'],
    ]);
  });

  it('keeps a typed name as plain text', () => {
    view = createView();
    type(view, 'Hi @Jan');

    expect(view.state.doc.toString()).toBe('Hi @Jan');
    expect(widgets(view)).toEqual([]);
  });

  it('shows stored mentions as widgets once the names are known', () => {
    view = createView('Hi @[user:7]');
    view.dispatch({ effects: addMentionNames.of({ 7: 'Vera' }) });

    expect(widgets(view)).toEqual([['@Vera', '7']]);
  });

  it('deletes a mention as one unit', () => {
    view = createView();
    insertMention(view, 0, 0, { id: 1, name: 'Jan' });
    deleteCharBackward(view);
    deleteCharBackward(view);

    expect(view.state.doc.toString()).toBe('');
  });
});
