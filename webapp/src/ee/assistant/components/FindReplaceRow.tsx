import { alpha, Box, Checkbox, Typography } from '@mui/material';

import { components } from 'tg.service/apiSchema.generated';
import { findReplaceSegments } from 'tg.ee.module/assistant/findReplace';

type Match = components['schemas']['FindReplaceMatch'];

type Props = {
  row: Match;
  find: string;
  replace: string;
  caseSensitive: boolean;
  canEdit: boolean;
  selected: boolean;
  onToggle: () => void;
};

export const FindReplaceRow = ({
  row,
  find,
  replace,
  caseSensitive,
  canEdit,
  selected,
  onToggle,
}: Props) => (
  <Box
    data-cy="assistant-find-replace-row"
    display="flex"
    gap={1}
    px={canEdit ? 0.5 : 1.5}
    py={1}
    sx={{
      '&:not(:last-of-type)': {
        borderBottom: '1px solid',
        borderColor: 'divider',
      },
    }}
  >
    {canEdit && (
      <Checkbox
        size="small"
        sx={{ alignSelf: 'flex-start', mt: -0.5 }}
        checked={selected}
        onChange={onToggle}
      />
    )}
    <Box flex="0 0 28%" minWidth={0}>
      <Typography fontSize={14} sx={{ wordBreak: 'break-all' }}>
        {row.keyName}
      </Typography>
      {row.keyNamespace && (
        <Typography fontSize={12} color="text.secondary">
          {row.keyNamespace}
        </Typography>
      )}
    </Box>
    <Typography
      fontSize={14}
      flex={1}
      minWidth={0}
      sx={{ whiteSpace: 'pre-wrap', wordBreak: 'break-word' }}
    >
      {findReplaceSegments(row.text ?? '', find, caseSensitive).map(
        (segment, index) =>
          segment.match ? (
            <span key={index}>
              <Box
                component="del"
                sx={(theme) => ({
                  bgcolor: alpha(theme.palette.error.main, 0.2),
                })}
              >
                {segment.text}
              </Box>
              {replace && (
                <Box
                  component="ins"
                  sx={(theme) => ({
                    textDecoration: 'none',
                    bgcolor: alpha(theme.palette.success.main, 0.2),
                  })}
                >
                  {replace}
                </Box>
              )}
            </span>
          ) : (
            <span key={index}>{segment.text}</span>
          )
      )}
    </Typography>
  </Box>
);
