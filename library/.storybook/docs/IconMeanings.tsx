import { useState } from 'react';
import { Box, TextField } from '@mui/material';
import { DocsTheme } from './DocsTheme';
import type { IconSource } from './iconMeta';
import { anchorOf, iconEntries, meaningOf } from './iconMeta';

const SOURCES: { source: IconSource; label: string }[] = [
  { source: 'untitled', label: 'Untitled UI' },
  { source: 'custom', label: 'Tolgee custom icons' },
];

export const IconMeanings = () => {
  const [query, setQuery] = useState('');
  const q = query.trim().toLowerCase();

  const rows = SOURCES.flatMap(({ source, label }) =>
    iconEntries(source)
      .map(([name, Icon]) => ({
        source,
        label,
        name,
        Icon,
        meaning: meaningOf(source, name),
      }))
      .filter(
        ({ name, meaning }) =>
          !q ||
          name.toLowerCase().includes(q) ||
          (meaning?.means.toLowerCase().includes(q) ?? false),
      ),
  );

  return (
    <DocsTheme>
      <Box sx={{ my: 2, color: 'text.primary' }}>
        <TextField
          size="small"
          fullWidth
          value={query}
          placeholder="Filter by name or meaning…"
          onChange={(e) => setQuery(e.target.value)}
          sx={{ mb: 2 }}
        />

        {rows.map(({ source, label, name, Icon, meaning }) => (
          <Box
            key={`${source}-${name}`}
            id={anchorOf(source, name)}
            sx={{
              display: 'grid',
              gridTemplateColumns: '28px 210px 1fr',
              alignItems: 'start',
              gap: 2,
              py: 1,
              borderBottom: (theme) => `1px solid ${theme.palette.divider}`,
              scrollMarginTop: '80px',
            }}
          >
            <Box sx={{ pt: 0.25 }}>
              <Icon width={20} height={20} />
            </Box>
            <Box>
              <Box
                sx={{
                  display: 'flex',
                  alignItems: 'center',
                  gap: 1,
                  fontFamily: 'monospace',
                  typography: 'caption',
                }}
              >
                {name}
              </Box>
              <Box sx={{ typography: 'overline', color: 'text.secondary' }}>
                {label}
              </Box>
            </Box>
            <Box>
              <Box sx={{ typography: 'body2' }}>
                {meaning?.means ?? (
                  <Box component="span" sx={{ color: 'error.main' }}>
                    No meaning documented yet — add it to
                    .storybook/docs/iconMeta.ts
                  </Box>
                )}
              </Box>
            </Box>
          </Box>
        ))}

        {!rows.length && (
          <Box sx={{ typography: 'body2', color: 'text.secondary' }}>
            Nothing matches “{query}”.
          </Box>
        )}
      </Box>
    </DocsTheme>
  );
};
