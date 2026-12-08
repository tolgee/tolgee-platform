import {
  decodeProjectAppModuleKey,
  getProjectAppPageUrl,
} from 'tg.constants/links';

describe('project app page url helpers', () => {
  it.each([['with/slash'], ['50%'], ['two words'], ['přehled 📊']])(
    'round-trips the module key %s through the built link',
    (key) => {
      const url = getProjectAppPageUrl(1, 2, key);
      const lastSegment = url.split('/').pop() as string;
      expect(lastSegment).toBe(encodeURIComponent(key));
      expect(decodeProjectAppModuleKey(lastSegment)).toBe(key);
    }
  );

  it('falls back to the raw value for a malformed percent sequence', () => {
    expect(decodeProjectAppModuleKey('%E0%A4%A')).toBe('%E0%A4%A');
  });
});
