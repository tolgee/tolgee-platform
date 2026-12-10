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
  'apple_strings',
  'apple_xcstrings',
].map(getFormatById);

/** Their file is written whole: the first push can reorder and reformat a file that is already there. */
export const GIT_WHOLE_FILE_FORMATS = [
  'android_xml',
  'compose_xml',
  'apple_strings',
];

const JSON_EXTENSION = 'json';

/**
 * The format a path gives away by its extension, when it is not a JSON one. Which of the JSON
 * formats a `.json` file is shows only in its content.
 */
const APPLE_EXTENSION = 'strings';
const CATALOG_EXTENSION = 'xcstrings';

export const findGitFormatByPath = (path: string) => {
  // A language's plurals are in a .stringsdict file next to its .strings file.
  const file = path.endsWith(`.${APPLE_EXTENSION}dict`)
    ? path.slice(0, -'dict'.length)
    : path;
  const ofExtension = GIT_FORMATS.filter(
    (f) => f.extension !== JSON_EXTENSION && file.endsWith(`.${f.extension}`)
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
  if (extension === APPLE_EXTENSION) {
    return {
      file: 'en.lproj/Localizable.strings',
      namespaced: 'en.lproj/Common.strings',
    };
  }
  if (extension === CATALOG_EXTENSION) {
    return {
      file: 'Localizable.xcstrings',
      namespaced: '{namespace}.xcstrings',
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
