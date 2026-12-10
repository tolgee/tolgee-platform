import { SVGProps } from 'react';

import { GitHub, GitLab } from 'tg.component/CustomIcons';

import { GitProviderType } from 'tg.ee.module/developer/git/gitConnect';

type Props = SVGProps<SVGSVGElement> & { provider: GitProviderType };

export const GitProviderIcon = ({ provider, ...props }: Props) => {
  if (provider === 'GITLAB') {
    return <GitLab {...props} />;
  }
  return <GitHub {...props} />;
};
