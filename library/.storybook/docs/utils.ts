export const flattenColors = (
  value: unknown,
  prefix = '',
): Record<string, string> => {
  if (isColor(value)) return { [prefix]: value };
  if (!value || typeof value !== 'object') return {};
  return Object.entries(value).reduce<Record<string, string>>(
    (acc, [k, v]) =>
      Object.assign(acc, flattenColors(v, prefix ? `${prefix}.${k}` : k)),
    {},
  );
};

export const groupByParentInLabelOrder = (keys: string[]) => {
  const groups = Map.groupBy(keys, (k) => splitName(k).group);
  groups.forEach((groupKeys) => groupKeys.sort(byLabel));
  return groups;
};

export const splitName = (key: string) => {
  const i = key.lastIndexOf('.');
  return i === -1
    ? { group: '', label: key }
    : { group: key.slice(0, i), label: key.slice(i + 1) };
};

export const byName = (a: string, b: string) =>
  a.localeCompare(b, 'en', { numeric: true, sensitivity: 'base' });

const isColor = (v: unknown): v is string =>
  typeof v === 'string' && /^(#|rgb|hsl)/.test(v.trim());

const byLabel = (a: string, b: string) => {
  const la = splitName(a).label;
  const lb = splitName(b).label;
  const diff = rankOf(la) - rankOf(lb);
  return diff !== 0 ? diff : byName(la, lb);
};

const rankOf = (label: string) => {
  const i = LABEL_ORDER.indexOf(label.toLowerCase());
  return i === -1 ? LABEL_ORDER.length : i;
};

const BASE = ['main', 'dark', 'light', 'contrast', 'contrastText'];
const EMPHASIS = ['primary', 'secondary', 'tertiary', 'disabled'];
const STATES = [
  'disabledBackground',
  'hover',
  'selected',
  'focus',
  'focusVisible',
  'active',
];
const BORDERS = ['outlinedBorder', 'enabledBorder', 'hoverBorder'];
const SURFACES = [
  'background',
  'backgroundDark',
  'backgroundDarkHover',
  'fill',
  'color',
  'onDark',
  'onDarkHover',
];

const LABEL_ORDER = [
  ...BASE,
  ...EMPHASIS,
  ...STATES,
  ...BORDERS,
  ...SURFACES,
].map((n) => n.toLowerCase());
