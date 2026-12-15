import type { ComponentType } from 'react';
import { Box } from '@mui/material';
import * as illustrations from '../../src/illustrations';
import { DocsTheme } from './DocsTheme';

type Illustration = string | ComponentType<{ width?: number }>;

const BELONGS_TO: Record<string, string> = {
  GlossaryEmpty: 'The glossary, before the first term has been added.',
  PromptImage: 'The AI prompts list, before the first prompt has been saved.',
  SelfHostedPlaceholder: 'The self-hosted plans list, in place of a plan card.',
  brokenMouseUrl: 'The global error page.',
  sleepingMouseUrl: 'Empty lists — a list with nothing in it yet.',
  mouseYogaLightUrl: 'Sign-in and sign-up screens, light mode.',
  mouseYogaDarkUrl: 'Sign-in and sign-up screens, dark mode.',
  communityMouseUrl:
    'The banner inviting visitors of a public project to translate.',
  communityEmptyMouseLightUrl:
    'Community languages and contributors with nothing in them yet, light mode.',
  communityEmptyMouseDarkUrl:
    'Community languages and contributors with nothing in them yet, dark mode.',
  emailVerificationLightUrl:
    'The screen asking the user to verify their email, light mode.',
  emailVerificationDarkUrl:
    'The screen asking the user to verify their email, dark mode.',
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
      {Object.entries(illustrations as Record<string, Illustration>).map(
        ([name, illustration]) => (
          <Box
            key={name}
            sx={{
              display: 'grid',
              gridTemplateColumns: '160px 1fr',
              alignItems: 'center',
              gap: 3,
              py: 2,
              borderBottom: (theme) => `1px solid ${theme.palette.divider}`,
            }}
          >
            <Box
              sx={{
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                p: 1,
                borderRadius: 1,
                background: (theme) => theme.palette.background.paper,
              }}
            >
              <Preview illustration={illustration} />
            </Box>
            <Box>
              <Box sx={{ fontFamily: 'monospace', typography: 'caption' }}>
                {name}
              </Box>
              <Box sx={{ typography: 'body2', mt: 0.5 }}>
                {BELONGS_TO[name] ?? (
                  <Box component="span" sx={{ color: 'error.main' }}>
                    Not documented yet — say where it belongs in
                    .storybook/docs/IllustrationGallery.tsx
                  </Box>
                )}
              </Box>
            </Box>
          </Box>
        ),
      )}
    </Box>
  </DocsTheme>
);
