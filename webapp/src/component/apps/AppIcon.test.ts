import { isRenderableAppIcon } from 'tg.component/apps/AppIcon';

describe('isRenderableAppIcon', () => {
  it.each([
    ['https://example.com/icon.png', true],
    ['🌍', true],
    ['OK', true],
    ['A B', true],
    ['Hi!', true],
    ['globe', false],
    ['my-icon', false],
    ['icon_1', false],
    ['icon.png', false],
  ])('%s -> %s', (icon, expected) => {
    expect(isRenderableAppIcon(icon)).toBe(expected);
  });
});
