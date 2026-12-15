import { useSyncExternalStore } from 'react';
import { addons } from 'storybook/preview-api';
// The event constants have no public entry in storybook 10.
import { GLOBALS_UPDATED, SET_GLOBALS } from 'storybook/internal/core-events';
import { THEME_KEYS } from '../themeKeys';

type Mode = 'light' | 'dark';
type GlobalsEvent = { globals?: Record<string, unknown> };

// `useGlobals()` throws here: preview hooks are only valid in decorators and story functions.
export const useThemeMode = (): Mode =>
  useSyncExternalStore(subscribe, () => currentMode);

const subscribe = (onChange: () => void) => {
  listeners.add(onChange);
  return () => {
    listeners.delete(onChange);
  };
};

const modeOf = (globals?: Record<string, unknown>): Mode =>
  globals?.theme === THEME_KEYS.dark ? 'dark' : 'light';

const globalsFromUrl = () =>
  Object.fromEntries(
    new URLSearchParams(window.location.search)
      .get('globals')
      ?.split(';')
      .map((pair) => pair.split(':')) ?? [],
  );

// Tracked for the whole preview, not per page: Storybook emits the globals of a newly selected
// entry before that page mounts, so a page that only listened from mount would miss them.
let currentMode: Mode = modeOf(globalsFromUrl());
const listeners = new Set<() => void>();

const onGlobals = ({ globals }: GlobalsEvent) => {
  currentMode = modeOf(globals);
  listeners.forEach((listener) => listener());
};

addons.getChannel().on(GLOBALS_UPDATED, onGlobals);
addons.getChannel().on(SET_GLOBALS, onGlobals);
