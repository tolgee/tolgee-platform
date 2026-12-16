import type { ComponentType } from 'react';
import { Box } from '@mui/material';
import * as illustrations from '../../src/illustrations';
import { DocsTheme } from './DocsTheme';
import { DARK_THEME, LIGHT_THEME } from './themes';

type Illustration = string | ComponentType<{ width?: number }>;

const BELONGS_TO: Record<string, string> = {
  GlossaryEmpty: 'The glossary, before the first term has been added.',
  PromptImage: 'The AI prompts list, before the first prompt has been saved.',
  SelfHostedPlaceholder: 'The self-hosted plans list, in place of a plan card.',
  brokenMouseUrl: 'The global error page.',
  sleepingMouseUrl: 'Not used in the app at the moment.',
  mouseYogaUrl: 'Sign-in and sign-up screens.',
  communityMouseUrl:
    'The banner inviting visitors of a public project to translate.',
  communityEmptyMouseUrl: 'Empty lists and empty community views.',
  emailVerificationUrl: 'The screen asking the user to verify their email.',
};

type Entry = {
  name: string;
  variants: {
    mode?: 'light' | 'dark';
    name: string;
    illustration: Illustration;
  }[];
};

const MODE_SUFFIX = /(Light|Dark)(Url)?$/;

const entries = (): Entry[] => {
  const byName = new Map<string, Entry>();
  for (const [name, illustration] of Object.entries(
    illustrations as Record<string, Illustration>,
  )) {
    const match = name.match(MODE_SUFFIX);
    const key = match ? name.replace(MODE_SUFFIX, '$2') : name;
    const entry = byName.get(key) ?? { name: key, variants: [] };
    entry.variants.push({
      mode: match ? (match[1].toLowerCase() as 'light' | 'dark') : undefined,
      name,
      illustration,
    });
    byName.set(key, entry);
  }
  return [...byName.values()].map((entry) => ({
    ...entry,
    variants: entry.variants.sort(
      (a, b) => Number(a.mode === 'dark') - Number(b.mode === 'dark'),
    ),
  }));
};

const Preview = ({ illustration }: { illustration: Illustration }) => {
  if (typeof illustration === 'string') {
    return (
      <Box
        component="img"
        src={illustration}
        alt=""
        sx={{ maxWidth: 120, maxHeight: 120 }}
      />
    );
  }
  const Component = illustration;
  return <Component width={120} />;
};

export const IllustrationGallery = () => (
  <DocsTheme>
    <Box sx={{ my: 2, color: 'text.primary' }}>
      {entries().map(({ name, variants }) => (
        <Box
          key={name}
          sx={{
            display: 'grid',
            gridTemplateColumns: '336px 1fr',
            alignItems: 'center',
            gap: 3,
            py: 2,
            borderBottom: (theme) => `1px solid ${theme.palette.divider}`,
          }}
        >
          <Box sx={{ display: 'flex', gap: 2 }}>
            {variants.map((variant) => (
              <Box key={variant.name} sx={{ width: 160 }}>
                <Box
                  sx={{
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'center',
                    height: 136,
                    p: 1,
                    borderRadius: 1,
                    background: (theme) =>
                      variant.mode
                        ? (variant.mode === 'dark' ? DARK_THEME : LIGHT_THEME)
                            .palette.background.default
                        : theme.palette.background.paper,
                    border: (theme) => `1px solid ${theme.palette.divider}`,
                  }}
                >
                  <Preview illustration={variant.illustration} />
                </Box>
                <Box
                  sx={{
                    fontFamily: 'monospace',
                    typography: 'caption',
                    mt: 0.5,
                    wordBreak: 'break-all',
                  }}
                >
                  {variant.name}
                </Box>
              </Box>
            ))}
          </Box>
          <Box sx={{ typography: 'body2' }}>
            {BELONGS_TO[name] ?? (
              <Box component="span" sx={{ color: 'error.main' }}>
                Not documented yet — say where it belongs in
                .storybook/docs/IllustrationGallery.tsx
              </Box>
            )}
          </Box>
        </Box>
      ))}
    </Box>
  </DocsTheme>
);
