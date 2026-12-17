import {
  excludedKeyIds,
  parseFindReplaceArguments,
  findReplaceSegments,
  isKeySelected,
  selectAllKeys,
  selectedKeyCount,
  selectNoKeys,
  toggleKey,
} from 'tg.ee.module/assistant/findReplace';

const plain = (text: string) => ({ text, match: false });
const match = (text: string) => ({ text, match: true });

describe('findReplaceSegments', () => {
  it('splits every occurrence ignoring case by default', () => {
    expect(findReplaceSegments('The Dog and the dog', 'dog', false)).toEqual([
      plain('The '),
      match('Dog'),
      plain(' and the '),
      match('dog'),
    ]);
  });

  it('matches the exact case only when case sensitive', () => {
    expect(findReplaceSegments('The Dog and the dog', 'dog', true)).toEqual([
      plain('The Dog and the '),
      match('dog'),
    ]);
  });

  it('takes overlapping candidates left to right without overlap', () => {
    expect(findReplaceSegments('aaa', 'aa', false)).toEqual([
      match('aa'),
      plain('a'),
    ]);
  });

  it('treats regex and like characters literally', () => {
    expect(findReplaceSegments('50% off.now', '%', false)).toEqual([
      plain('50'),
      match('%'),
      plain(' off.now'),
    ]);
    expect(findReplaceSegments('off.now', '.*', false)).toEqual([
      plain('off.now'),
    ]);
  });

  it('returns the text as one plain segment without a match', () => {
    expect(findReplaceSegments('cat', 'dog', false)).toEqual([plain('cat')]);
    expect(findReplaceSegments('', 'dog', false)).toEqual([]);
  });
});

describe('parseFindReplaceArguments', () => {
  it('defaults to an empty replacement and case insensitive', () => {
    expect(
      parseFindReplaceArguments({ projectId: 1, languageTag: 'en', find: 'a' })
    ).toEqual({
      projectId: 1,
      languageTag: 'en',
      find: 'a',
      replace: '',
      caseSensitive: false,
    });
  });

  it('rejects arguments without a project, language or text', () => {
    expect(parseFindReplaceArguments({ languageTag: 'en', find: 'a' })).toBe(
      undefined
    );
    expect(
      parseFindReplaceArguments({ projectId: 1, languageTag: 'en', find: '' })
    ).toBe(undefined);
  });
});

describe('excludedKeyIds', () => {
  const pages = [[1, 2], [3, 4], [5]];
  const fetchPage = (page: number) => Promise.resolve(pages[page]);

  it('sends the deselected keys when all were selected', async () => {
    const selection = toggleKey(selectAllKeys(), 3);
    expect(await excludedKeyIds(selection, 5, 2, fetchPage)).toEqual([3]);
  });

  it('excludes every other match across all pages when only some were picked', async () => {
    const selection = toggleKey(toggleKey(selectNoKeys(), 2), 5);
    expect(await excludedKeyIds(selection, 5, 2, fetchPage)).toEqual([1, 3, 4]);
  });
});

describe('key selection', () => {
  it('counts and checks keys in both modes', () => {
    const all = toggleKey(selectAllKeys(), 7);
    expect(isKeySelected(all, 7)).toBe(false);
    expect(isKeySelected(all, 8)).toBe(true);
    expect(selectedKeyCount(all, 10)).toBe(9);
    const some = toggleKey(selectNoKeys(), 7);
    expect(isKeySelected(some, 7)).toBe(true);
    expect(selectedKeyCount(some, 10)).toBe(1);
  });
});
