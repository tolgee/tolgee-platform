import { useState } from 'react';
import { alpha, Box, ButtonBase, styled } from '@mui/material';
import { T } from '@tolgee/react';
import { ChevronDown, ChevronRight } from '@untitled-ui/icons-react';

import { GitDiffLine, GitFileDiffData } from './gitDiff';

export const MONOSPACE = `ui-monospace, SFMono-Regular, SF Mono, Menlo, Consolas, Liberation Mono, monospace`;

const StyledFile = styled('div')`
  border: 1px solid ${({ theme }) => theme.palette.divider};
  border-radius: ${({ theme }) => theme.shape.borderRadius}px;
  overflow: hidden;
`;

const StyledHeader = styled(ButtonBase)`
  display: flex;
  justify-content: flex-start;
  width: 100%;
  gap: ${({ theme }) => theme.spacing(1.25)};
  padding: ${({ theme }) => theme.spacing(1, 1.5)};
  background: ${({ theme }) => theme.palette.background.default};
  ${({ theme }) => theme.typography.body2};
  font-family: ${MONOSPACE};
`;

const StyledPath = styled('span')`
  font-family: ${MONOSPACE};
  flex-grow: 1;
  text-align: left;
  overflow-wrap: anywhere;
`;

export const StyledAdded = styled('span')`
  color: ${({ theme }) => theme.palette.success.main};
  font-weight: 500;
`;

export const StyledRemoved = styled('span')`
  color: ${({ theme }) => theme.palette.error.main};
  font-weight: 500;
`;

const StyledLines = styled('div')`
  border-top: 1px solid ${({ theme }) => theme.palette.divider};
  ${({ theme }) => theme.typography.caption};
  font-family: ${MONOSPACE};
  overflow-x: auto;
`;

const StyledLine = styled('div')`
  display: grid;
  grid-template-columns: 40px 40px 18px minmax(0, 1fr);
  white-space: pre-wrap;
  overflow-wrap: anywhere;

  &.added {
    background: ${({ theme }) => alpha(theme.palette.success.main, 0.14)};
  }
  &.removed {
    background: ${({ theme }) => alpha(theme.palette.error.main, 0.14)};
  }
`;

const StyledNumber = styled('span')`
  text-align: right;
  padding-right: ${({ theme }) => theme.spacing(1)};
  color: ${({ theme }) => theme.palette.text.secondary};
  user-select: none;
`;

const StyledNote = styled('div')`
  border-top: 1px solid ${({ theme }) => theme.palette.divider};
  padding: ${({ theme }) => theme.spacing(1, 1.5)};
  ${({ theme }) => theme.typography.body2};
  color: ${({ theme }) => theme.palette.text.secondary};
`;

const SIGN = { added: '+', removed: '-', context: ' ' };

const Line = ({ line }: { line: GitDiffLine }) => (
  <StyledLine className={line.kind}>
    <StyledNumber>{line.oldNumber}</StyledNumber>
    <StyledNumber>{line.newNumber}</StyledNumber>
    <span>{SIGN[line.kind]}</span>
    <span>{line.text}</span>
  </StyledLine>
);

type Props = {
  diff: GitFileDiffData;
};

export const GitFileDiff = ({ diff }: Props) => {
  const [open, setOpen] = useState(true);
  const { file } = diff;

  return (
    <StyledFile data-cy="git-preview-file" data-cy-path={file.path}>
      <StyledHeader
        disableRipple
        onClick={() => setOpen(!open)}
        aria-expanded={open}
      >
        {open ? (
          <ChevronDown width={18} height={18} />
        ) : (
          <ChevronRight width={18} height={18} />
        )}
        <StyledPath>{file.path}</StyledPath>
        {file.tooLarge ? (
          <Box color="text.secondary">
            <T
              keyName="git_preview_file_keys"
              defaultValue="{changed} changed, {added} added"
              params={{ changed: file.changedKeys, added: file.addedKeys }}
            />
          </Box>
        ) : (
          <>
            <StyledAdded>+{diff.added}</StyledAdded>
            <StyledRemoved>−{diff.removed}</StyledRemoved>
          </>
        )}
      </StyledHeader>
      {open && file.tooLarge && (
        <StyledNote>
          <T
            keyName="git_preview_file_too_large"
            defaultValue="This file is too large to show."
          />
        </StyledNote>
      )}
      {open && !file.tooLarge && (
        <StyledLines>
          {diff.hunks.flat().map((line, index) => (
            <Line key={index} line={line} />
          ))}
        </StyledLines>
      )}
    </StyledFile>
  );
};
