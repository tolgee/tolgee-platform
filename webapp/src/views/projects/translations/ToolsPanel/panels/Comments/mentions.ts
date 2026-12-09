// Same format as CommentMentions.kt on the backend.
export const MENTION_TOKEN = /@\[user:(\d+)]/g;

export type Mention = { id: number; name: string };

export const toMentionTokens = (text: string, mentions: Mention[]) =>
  [...mentions]
    .sort((a, b) => b.name.length - a.name.length)
    .reduce(
      (result, { id, name }) => result.replaceAll(`@${name}`, `@[user:${id}]`),
      text
    );
