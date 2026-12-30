export type EncodedSelection = string[];

const NONE = 'NONE';
const EXCLUDE = '!';

export const encodeSelection = (
  selected: string[],
  all: string[],
  previous: EncodedSelection
): EncodedSelection => {
  if (sameSet(selected, all)) return [];
  if (selected.length === 0) return [NONE];
  const missing = all.filter((v) => !selected.includes(v));
  return isEverythingExcept(previous) && missing.length <= selected.length
    ? encodeExclusion(missing)
    : selected;
};

export const encodeExclusion = (values: string[]): EncodedSelection =>
  values.map((v) => EXCLUDE + v);

export const decodeSelection = (param: EncodedSelection, all: string[]) => {
  if (isNone(param)) return [];
  const { included, excluded } = parseSelection(param);
  return all.filter(
    (v) => !excluded.includes(v) && (!included.length || included.includes(v))
  );
};

export const parseSelection = (param: EncodedSelection) => {
  const values = param.filter((v) => v !== NONE);
  return {
    included: values.filter((v) => !v.startsWith(EXCLUDE)),
    excluded: values
      .filter((v) => v.startsWith(EXCLUDE))
      .map((v) => v.slice(EXCLUDE.length)),
  };
};

export const NOTHING: EncodedSelection = [NONE];

export const isNone = (param: EncodedSelection) => param[0] === NONE;

const isEverythingExcept = (param: EncodedSelection) =>
  param.every((v) => v.startsWith(EXCLUDE));

export const sameSet = (a: string[], b: string[]) =>
  a.length === b.length && a.every((v) => b.includes(v));
