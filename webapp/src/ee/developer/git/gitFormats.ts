import { getFormatById } from 'tg.views/projects/export/components/formatGroups';

/** The formats Tolgee can patch in place, in the order they are offered. */
export const GIT_FORMATS = [
  'native_json',
  'generic_structured_json',
  'i18next_flat_json',
  'i18next_structured_json',
  'flutter_arb',
].map(getFormatById);

const JSON_EXTENSION = 'json';

/**
 * The format a path gives away by its extension, when it is not a JSON one. Which of the JSON
 * formats a `.json` file is shows only in its content.
 */
export const findGitFormatByPath = (path: string) =>
  GIT_FORMATS.find(
    (f) => f.extension !== JSON_EXTENSION && path.endsWith(`.${f.extension}`)
  );

export const isJsonPath = (path: string) => path.endsWith(`.${JSON_EXTENSION}`);

export const findGitFormat = (
  format: string,
  structureDelimiter: string | undefined
) =>
  GIT_FORMATS.find(
    (f) =>
      f.format === format &&
      Boolean(f.structured) === Boolean(structureDelimiter)
  );
