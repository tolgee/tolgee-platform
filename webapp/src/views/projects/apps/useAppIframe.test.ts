import { safeOrigin, safeResolve } from 'tg.views/projects/apps/useAppIframe';

describe('safeOrigin', () => {
  it('extracts the origin of a base URL with a path', () => {
    expect(safeOrigin('https://app.example.com/base/')).toBe(
      'https://app.example.com'
    );
  });

  it('keeps a non-default port', () => {
    expect(safeOrigin('http://localhost:5180/x')).toBe('http://localhost:5180');
  });

  it('returns null for an invalid URL', () => {
    expect(safeOrigin('not a url')).toBe(null);
  });
});

describe('safeResolve', () => {
  it('resolves a relative entry against a base URL with a path', () => {
    expect(safeResolve('https://app.example.com/base/', 'page.html')).toBe(
      'https://app.example.com/base/page.html'
    );
  });

  it('resolves a root-relative entry against the origin, not the base path', () => {
    expect(safeResolve('https://app.example.com/base/', '/entry')).toBe(
      'https://app.example.com/entry'
    );
  });

  it('replaces the last base segment when the base has no trailing slash', () => {
    expect(safeResolve('https://app.example.com/base', 'page.html')).toBe(
      'https://app.example.com/page.html'
    );
  });

  it('keeps an absolute entry URL as is', () => {
    expect(
      safeResolve('https://app.example.com/', 'https://other.example.com/x')
    ).toBe('https://other.example.com/x');
  });

  it('returns null when the base is invalid and the entry is relative', () => {
    expect(safeResolve('not a url', 'page.html')).toBe(null);
  });
});
