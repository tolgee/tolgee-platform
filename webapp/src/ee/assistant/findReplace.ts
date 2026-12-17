export type FindReplaceArguments = {
  projectId: number;
  languageTag: string;
  find: string;
  replace: string;
  caseSensitive: boolean;
};

export type FindReplaceSegment = { text: string; match: boolean };

export function parseFindReplaceArguments(
  args: Record<string, unknown>
): FindReplaceArguments | undefined {
  const { projectId, languageTag, find, replace } = args;
  if (
    typeof projectId !== 'number' ||
    typeof languageTag !== 'string' ||
    typeof find !== 'string' ||
    !find
  ) {
    return undefined;
  }
  return {
    projectId,
    languageTag,
    find,
    replace: typeof replace === 'string' ? replace : '',
    caseSensitive: args.caseSensitive === true,
  };
}

const sameChar = (a: string, b: string) =>
  a === b ||
  a.toUpperCase() === b.toUpperCase() ||
  a.toLowerCase() === b.toLowerCase();

/** Mirrors Kotlin's `String.replace(find, replace, ignoreCase)` used by TranslationFindReplaceService. */
export function findReplaceSegments(
  text: string,
  find: string,
  caseSensitive: boolean
): FindReplaceSegment[] {
  const matchesAt = (index: number) =>
    caseSensitive
      ? text.startsWith(find, index)
      : index + find.length <= text.length &&
        [...Array(find.length).keys()].every((i) =>
          sameChar(text[index + i], find[i])
        );
  const segments: FindReplaceSegment[] = [];
  let plainStart = 0;
  let index = 0;
  while (find && index + find.length <= text.length) {
    if (!matchesAt(index)) {
      index++;
      continue;
    }
    if (index > plainStart) {
      segments.push({ text: text.slice(plainStart, index), match: false });
    }
    segments.push({
      text: text.slice(index, index + find.length),
      match: true,
    });
    index += find.length;
    plainStart = index;
  }
  if (plainStart < text.length) {
    segments.push({ text: text.slice(plainStart), match: false });
  }
  return segments;
}

export type KeySelection =
  | { mode: 'all'; excluded: Set<number> }
  | { mode: 'some'; included: Set<number> };

export const selectAllKeys = (): KeySelection => ({
  mode: 'all',
  excluded: new Set(),
});

export const selectNoKeys = (): KeySelection => ({
  mode: 'some',
  included: new Set(),
});

export const isKeySelected = (selection: KeySelection, keyId: number) =>
  selection.mode === 'all'
    ? !selection.excluded.has(keyId)
    : selection.included.has(keyId);

export const selectedKeyCount = (selection: KeySelection, total: number) =>
  selection.mode === 'all'
    ? Math.max(0, total - selection.excluded.size)
    : selection.included.size;

export function toggleKey(
  selection: KeySelection,
  keyId: number
): KeySelection {
  const flip = (ids: Set<number>) => {
    const next = new Set(ids);
    next.has(keyId) ? next.delete(keyId) : next.add(keyId);
    return next;
  };
  return selection.mode === 'all'
    ? { mode: 'all', excluded: flip(selection.excluded) }
    : { mode: 'some', included: flip(selection.included) };
}

/** The server replaces every match except the excluded keys, so "only these" is turned into "all but these". */
export async function excludedKeyIds(
  selection: KeySelection,
  total: number,
  pageSize: number,
  fetchPage: (page: number) => Promise<number[]>
): Promise<number[]> {
  if (selection.mode === 'all') {
    return [...selection.excluded];
  }
  const ids: number[] = [];
  for (let page = 0; page * pageSize < total; page++) {
    ids.push(...(await fetchPage(page)));
  }
  return ids.filter((id) => !selection.included.has(id));
}
