import { ComponentType, SVGProps } from 'react';
import {
  Button,
  DialogActions,
  DialogContent,
  styled,
  Typography,
} from '@mui/material';
import { T, useTranslate } from '@tolgee/react';

import {
  AzureDevOps,
  Bitbucket,
  GitHub,
  GitLab,
} from 'tg.component/CustomIcons';

import { useGoToGitHub } from 'tg.ee.module/developer/git/gitConnect';
import {
  GitHubLink,
  StyledHelp,
} from 'tg.ee.module/developer/git/GitConnectHelp';
import { GitWaitingNotice } from 'tg.ee.module/developer/git/GitWaitingNotice';

const COMING_PROVIDERS: [string, ComponentType<SVGProps<SVGSVGElement>>][] = [
  ['GitLab', GitLab],
  ['Azure DevOps', AzureDevOps],
  ['Bitbucket', Bitbucket],
];

const StyledContent = styled(DialogContent)`
  display: grid;
  gap: ${({ theme }) => theme.spacing(1.75)};
  width: 85vw;
  max-width: 600px;
`;

const StyledProviders = styled('div')`
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: ${({ theme }) => theme.spacing(1.5)};
`;

const StyledProvider = styled('button')`
  display: flex;
  align-items: center;
  gap: ${({ theme }) => theme.spacing(1.25)};
  height: 56px;
  padding: ${({ theme }) => theme.spacing(0, 1.75)};
  border: 1px solid ${({ theme }) => theme.palette.divider};
  border-radius: ${({ theme }) => theme.shape.borderRadius}px;
  background: ${({ theme }) => theme.palette.background.paper};
  color: ${({ theme }) => theme.palette.text.primary};
  font: inherit;
  text-align: left;
  white-space: nowrap;
  cursor: pointer;

  &:hover:not(:disabled),
  &:focus-visible {
    border-color: ${({ theme }) => theme.palette.primary.main};
    outline: none;
  }

  &:disabled {
    color: ${({ theme }) => theme.palette.text.disabled};
    cursor: default;
  }

  svg {
    flex: none;
  }
`;

const StyledName = styled('span')`
  flex: 1;
`;

const StyledBadge = styled('span')`
  padding: ${({ theme }) => theme.spacing(0.25, 1)};
  border-radius: 11px;
  ${({ theme }) => theme.typography.caption};
  font-weight: 500;
  color: ${({ theme }) => theme.palette.text.secondary};
  background: ${({ theme }) => theme.palette.emphasis[100]};
`;

const StyledInstalled = styled(StyledBadge)`
  color: ${({ theme }) => theme.palette.success.main};
  background: ${({ theme }) => theme.palette.tokens.success._states.selected};
`;

type Props = {
  /** GitHub already has repositories in the organization's list. */
  installed: boolean;
  /** A member's request waits for an owner on GitHub. */
  waiting: boolean;
  onGitHub: () => void;
  onClose: () => void;
};

export const GitProviderStep = ({
  installed,
  waiting,
  onGitHub,
  onClose,
}: Props) => {
  const { t } = useTranslate();
  const gitHub = useGoToGitHub();

  return (
    <>
      <StyledContent>
        <Typography color="text.secondary">
          {t(
            'git_connect_provider_question',
            'Where is your repository hosted?'
          )}
        </Typography>
        <StyledProviders>
          <StyledProvider
            type="button"
            disabled={gitHub.isLoading}
            onClick={installed ? onGitHub : gitHub.signIn}
            data-cy="git-connect-github-button"
          >
            <GitHub width={22} height={22} />
            <StyledName>GitHub</StyledName>
            {installed && (
              <StyledInstalled data-cy="git-connect-provider-installed">
                {t('git_connect_provider_installed', 'Installed')}
              </StyledInstalled>
            )}
          </StyledProvider>
          {COMING_PROVIDERS.map(([name, Icon]) => (
            <StyledProvider
              key={name}
              type="button"
              disabled
              data-cy="git-connect-provider-soon"
            >
              <Icon width={22} height={22} />
              <StyledName>{name}</StyledName>
              <StyledBadge>
                {t('git_connect_provider_soon', 'Coming soon')}
              </StyledBadge>
            </StyledProvider>
          ))}
        </StyledProviders>
        {!installed && (
          <StyledHelp>
            <T
              keyName="git_connect_install_hint"
              defaultValue="No repository offered after signing in? <link>Install the app on GitHub</link>."
              params={{ link: <GitHubLink onClick={gitHub.changeAccess} /> }}
            />
          </StyledHelp>
        )}
        {waiting && !installed && <GitWaitingNotice />}
      </StyledContent>
      <DialogActions>
        <Button onClick={onClose} data-cy="git-connect-cancel">
          {t('global_cancel_button')}
        </Button>
      </DialogActions>
    </>
  );
};
