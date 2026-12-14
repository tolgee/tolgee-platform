import { EditorState, StateEffect, StateField } from '@codemirror/state';
import {
  Decoration,
  DecorationSet,
  EditorView,
  WidgetType,
} from '@codemirror/view';

// Same format as CommentMentions.kt on the backend.
export const MENTION_TOKEN = /@\[user:(\d+)]/g;

export const mentionToken = (userId: number) => `@[user:${userId}]`;

type Names = Record<number, string>;

export const addMentionNames = StateEffect.define<Names>();

class MentionWidget extends WidgetType {
  constructor(readonly id: number, readonly name: string) {
    super();
  }

  eq(other: MentionWidget) {
    return other.id === this.id && other.name === this.name;
  }

  toDOM() {
    const span = document.createElement('span');
    span.className = 'cm-mention';
    span.textContent = `@${this.name}`;
    const attributes = {
      'data-cy': 'comment-input-mention',
      'data-cy-user-id': String(this.id),
    };
    Object.entries(attributes).forEach(([k, v]) => span.setAttribute(k, v));
    return span;
  }
}

const decorate = (state: EditorState, names: Names): DecorationSet =>
  Decoration.set(
    [...state.doc.toString().matchAll(MENTION_TOKEN)]
      .filter((match) => names[Number(match[1])] !== undefined)
      .map((match) =>
        Decoration.replace({
          widget: new MentionWidget(Number(match[1]), names[Number(match[1])]),
        }).range(match.index!, match.index! + match[0].length)
      )
  );

/**
 * The document keeps mentions as `@[user:id]`; a token whose user name is known
 * (passed via addMentionNames) is shown as one atomic "@Name" widget.
 */
export const mentions = StateField.define<{
  names: Names;
  decorations: DecorationSet;
}>({
  create: () => ({ names: {}, decorations: Decoration.none }),
  update: (value, tr) => {
    const added = tr.effects.filter((e) => e.is(addMentionNames));
    if (!added.length && !tr.docChanged) {
      return value;
    }
    const names = added.reduce(
      (all, e) => ({ ...all, ...(e.value as Names) }),
      value.names
    );
    return { names, decorations: decorate(tr.state, names) };
  },
  provide: (field) => [
    EditorView.decorations.from(field, (value) => value.decorations),
    EditorView.atomicRanges.of((view) => view.state.field(field).decorations),
  ],
});

export const insertMention = (
  view: EditorView,
  from: number,
  to: number,
  user: { id: number; name: string }
) => {
  const inserted = `${mentionToken(user.id)} `;
  view.dispatch({
    changes: { from, to, insert: inserted },
    selection: { anchor: from + inserted.length },
    effects: addMentionNames.of({ [user.id]: user.name }),
  });
};
