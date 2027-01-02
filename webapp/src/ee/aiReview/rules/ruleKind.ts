export const ruleKind = (rule: {
  never: boolean;
  mode: 'SCORE_ONLY' | 'ACTIVE';
}): 'NEVER' | 'SCORE_ONLY' | 'LIVE' => {
  if (rule.never) {
    return 'NEVER';
  }
  return rule.mode === 'SCORE_ONLY' ? 'SCORE_ONLY' : 'LIVE';
};
