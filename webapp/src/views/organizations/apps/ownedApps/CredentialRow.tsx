import React from 'react';
import { Box, Typography, styled } from '@mui/material';

export const StyledMono = styled('span')`
  font-family: monospace;
  font-size: 13px;
  color: ${({ theme }) => theme.palette.text.primary};
`;

export const StyledEllipsisMono = styled(StyledMono)`
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
`;

export const StyledMetaLine = styled('div')`
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: ${({ theme }) => theme.spacing(0.75)};
  color: ${({ theme }) => theme.palette.text.secondary};
  font-size: 13px;
`;

const StyledCredentialRow = styled('div')`
  display: grid;
  grid-template-columns: 220px 1fr auto;
  gap: ${({ theme }) => theme.spacing(2)};
  align-items: start;
  padding: ${({ theme }) => theme.spacing(1.75, 0)};
  & + & {
    border-top: 1px solid ${({ theme }) => theme.palette.divider};
  }
  ${({ theme }) => theme.breakpoints.down('md')} {
    grid-template-columns: 1fr;
  }
`;

export const CredentialRow = ({
  title,
  description,
  actions,
  children,
  dataCy,
}: {
  title: React.ReactNode;
  description: React.ReactNode;
  actions?: React.ReactNode;
  children: React.ReactNode;
  dataCy: string;
}) => (
  <StyledCredentialRow data-cy={dataCy}>
    <Box display="grid" gap={0.25}>
      <Typography variant="subtitle2">{title}</Typography>
      <Typography variant="caption" color="text.secondary">
        {description}
      </Typography>
    </Box>
    <Box minWidth={0} display="grid" gap={0.5} alignContent="center">
      {children}
    </Box>
    <Box display="flex" gap={0.5}>
      {actions}
    </Box>
  </StyledCredentialRow>
);
