import { getFormatById } from 'tg.views/projects/export/components/formatGroups';

/** The formats that can be pushed, in the order they are offered. */
export const GIT_FORMATS = [
  'native_json',
  'generic_structured_json',
  'i18next_flat_json',
  'i18next_structured_json',
  'flutter_arb',
  'android_xml',
  'compose_xml',
].map(getFormatById);

const JSON_EXTENSION = 'json';

/**
 * The format a path gives away by its extension, when it is not a JSON one. Which of the JSON
 * formats a `.json` file is shows only in its content.
 */
export const findGitFormatByPath = (path: string) => {
  const ofExtension = GIT_FORMATS.filter(
    (f) => f.extension !== JSON_EXTENSION && path.endsWith(`.${f.extension}`)
  );
  const compose = path.includes('composeResources/');
  return (
    ofExtension.find((f) => (f.id === 'compose_xml') === compose) ??
    ofExtension[0]
  );
};

const ANDROID_EXTENSION = 'xml';

/** Paths to show as examples of what to enter, for a format with the given extension. */
export const gitPathExamples = (extension: string) => {
  if (extension === ANDROID_EXTENSION) {
    return {
      file: 'res/values/strings.xml',
      namespaced: 'res/values/common.xml',
    };
  }
  return {
    file: `i18n/en.${extension}`,
    namespaced: `i18n/common/en.${extension}`,
  };
};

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
