import { describe, expect, it } from 'vitest';
import {
  decodeSelection,
  encodeExclusion,
  encodeSelection,
  isNone,
  parseSelection,
} from 'tg.fixtures/urlSelection';

const ALL = ['1', '2', '3', '4'];

describe('selection in the URL', () => {
  it.each([
    ['everything', [], ALL, []],
    ['nothing', [], [], ['NONE']],
    ['one unticked', [], ['1', '2', '3'], ['!4']],
    ['one ticked', ['NONE'], ['1'], ['1']],
    ['another one ticked', ['1'], ['1', '2'], ['1', '2']],
    [
      'most of them ticked one by one',
      ['1', '2'],
      ['1', '2', '3'],
      ALL.slice(0, 3),
    ],
    ['only one left ticked', ['!3', '!4'], ['1'], ['1']],
  ])('keeps %s', (_, previous, selected, param) => {
    expect(encodeSelection(selected, ALL, previous)).toEqual(param);
    expect(decodeSelection(param, ALL)).toEqual(selected);
  });

  it('keeps one picked person apart from everyone except the other', () => {
    expect(encodeSelection(['2'], ['1', '2'], ['NONE'])).toEqual(['2']);
  });

  it('includes a member who joins later in everyone except me', () => {
    const exceptMe = encodeExclusion(['1']);
    expect(decodeSelection(exceptMe, ['1', '2'])).toEqual(['2']);
    expect(decodeSelection(exceptMe, ['1', '2', '5'])).toEqual(['2', '5']);
  });

  it('knows who is excluded without the list of everyone', () => {
    expect(parseSelection(['!4'])).toEqual({ included: [], excluded: ['4'] });
    expect(isNone(['NONE'])).toBe(true);
  });
});
