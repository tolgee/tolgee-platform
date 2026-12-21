export const withoutTrailingSlash = (url: string | undefined) =>
  (url ?? '').replace(/\/+$/, '');
