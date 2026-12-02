import { getFormatById } from 'tg.views/projects/export/components/formatGroups';

/** The formats Tolgee can patch in place, in the order they are offered. */
export const GIT_FORMATS = [
  'native_json',
  'generic_structured_json',
  'i18next_flat_json',
  'i18next_structured_json',
].map(getFormatById);

export const findGitFormat = (
  format: string,
  structureDelimiter: string | undefined
) =>
  GIT_FORMATS.find(
    (f) =>
      f.format === format &&
      Boolean(f.structured) === Boolean(structureDelimiter)
  );
