import { Box } from '@mui/material';
import { DocsTheme } from './DocsTheme';
import type { IconSource } from './iconMeta';
import { ICON_MEANINGS, anchorOf, iconEntries } from './iconMeta';

export const IconGrid = ({ source }: { source: IconSource }) => (
  <DocsTheme>
    <Box
      sx={{
        display: 'grid',
        gridTemplateColumns: 'repeat(auto-fill, minmax(44px, 1fr))',
        gap: 0.5,
        my: 2,
      }}
    >
      {iconEntries(source).map(([name, Icon]) => (
        <Box
          key={name}
          component="a"
          href={`#${anchorOf(source, name)}`}
          title={`${name} — ${ICON_MEANINGS[source][name]?.means ?? 'no meaning yet'}`}
          sx={{
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            height: 44,
            borderRadius: 1,
            color: 'text.primary',
            border: (theme) => `1px solid ${theme.palette.divider}`,
            '&:hover': {
              background: (theme) => theme.palette.background.paper,
            },
          }}
        >
          <Icon width={20} height={20} />
        </Box>
      ))}
    </Box>
  </DocsTheme>
);
