import type { PaletteGroup } from './Swatches';

export const COLOR_SECTIONS = {
  brand: ['colors'],
  tokens: ['tokens'],
  surfaces: ['background', 'tile', 'cell', 'navbar'],
  editorAndActivity: ['editor', 'activity', 'marker'],
  banners: ['topBanner', 'exampleBanner', 'tipsBanner', 'revisionFilterBanner'],
} satisfies Record<string, PaletteGroup[]>;

export const CURATED_GROUPS: PaletteGroup[] =
  Object.values(COLOR_SECTIONS).flat();
