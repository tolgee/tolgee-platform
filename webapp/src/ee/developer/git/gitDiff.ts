import { structuredPatch } from 'diff';

import { components } from 'tg.service/apiSchema.generated';

type PreviewFile = components['schemas']['GitPreviewFileModel'];

export type GitDiffLine = {
  kind: 'added' | 'removed' | 'context';
  oldNumber?: number;
  newNumber?: number;
  text: string;
};

export type GitFileDiffData = {
  file: PreviewFile;
  hunks: GitDiffLine[][];
  added: number;
  removed: number;
};

const CONTEXT_LINES = 3;

export function buildGitFileDiff(file: PreviewFile): GitFileDiffData {
  if (file.tooLarge || file.after == null) {
    return { file, hunks: [], added: 0, removed: 0 };
  }
  const patch = structuredPatch(
    file.path,
    file.path,
    file.before ?? '',
    file.after,
    '',
    '',
    { context: CONTEXT_LINES }
  );
  const hunks = patch.hunks.map((hunk) => {
    let oldNumber = hunk.oldStart;
    let newNumber = hunk.newStart;
    return (
      hunk.lines
        // "\ No newline at end of file" is a note of the patch format, not a line of the file
        .filter((line) => !line.startsWith('\\'))
        .map((line): GitDiffLine => {
          const text = line.substring(1);
          if (line.startsWith('+')) {
            return { kind: 'added', newNumber: newNumber++, text };
          }
          if (line.startsWith('-')) {
            return { kind: 'removed', oldNumber: oldNumber++, text };
          }
          return {
            kind: 'context',
            oldNumber: oldNumber++,
            newNumber: newNumber++,
            text,
          };
        })
    );
  });
  const lines = hunks.flat();
  return {
    file,
    hunks,
    added: lines.filter((line) => line.kind === 'added').length,
    removed: lines.filter((line) => line.kind === 'removed').length,
  };
}
