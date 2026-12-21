import { execSync } from 'node:child_process';
import remarkGfm from 'remark-gfm';
import type { StorybookConfig } from '@storybook/react-vite';

const branchName = () => {
  if (process.env.GITHUB_HEAD_REF) return process.env.GITHUB_HEAD_REF;
  if (process.env.GITHUB_REF_NAME) return process.env.GITHUB_REF_NAME;
  try {
    return execSync('git rev-parse --abbrev-ref HEAD', {
      stdio: ['ignore', 'pipe', 'ignore'],
    })
      .toString()
      .trim();
  } catch {
    return 'local';
  }
};

export default {
  staticDirs: ['./assets'],
  // Order matters and storySort does not reach docs entries: the main page first, then any
  // further docs pages attached to the same component, then the stories themselves.
  stories: [
    '../src/**/stories.@(md|mdx)',
    '../src/**/*.@(md|mdx)',
    '../src/**/stories.@(js|jsx|ts|tsx)',
  ],
  addons: [
    {
      name: '@storybook/addon-docs',
      options: {
        mdxPluginOptions: {
          mdxCompileOptions: { remarkPlugins: [remarkGfm] },
        },
      },
    },
    '@storybook/addon-a11y',
    '@storybook/addon-themes',
    '@tolgee/storybook-addon',
  ],
  framework: {
    name: '@storybook/react-vite',
    options: {},
  },
  typescript: {
    check: true,
    reactDocgen: 'react-docgen-typescript',
  },
  viteFinal: (config) => ({
    ...config,
    define: {
      ...config.define,
      'import.meta.env.VITE_BRANCH_NAME': JSON.stringify(branchName()),
    },
  }),
} satisfies StorybookConfig;
