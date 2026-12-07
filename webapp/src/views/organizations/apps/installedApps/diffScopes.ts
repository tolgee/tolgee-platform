export type ScopeDiff = {
  added: string[];
  kept: string[];
  removed: string[];
};

export function diffScopes(granted: string[], requested: string[]): ScopeDiff {
  const grantedSet = new Set(granted);
  const requestedSet = new Set(requested);
  return {
    added: requested.filter((scope) => !grantedSet.has(scope)),
    kept: requested.filter((scope) => grantedSet.has(scope)),
    removed: granted.filter((scope) => !requestedSet.has(scope)),
  };
}
