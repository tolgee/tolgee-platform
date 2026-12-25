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
import { GitHubLink } from 'tg.ee.module/developer/git/GitHubLink';
import { StyledHelp } from 'tg.ee.module/developer/git/StyledHelp';
import { GitWaitingNotice } from 'tg.ee.module/developer/git/GitWaitingNotice';

const COMING_PROVIDERS: [string, ComponentType<SVGProps<SVGSVGElement>>][] = [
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

export const StyledProvider = styled('button')`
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
  border-radius: 9999px;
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
  /** The server has a GitHub App. Without one GitHub cannot be chosen. */
  gitHubAvailable: boolean;
  /** GitHub already has repositories in the organization's list. */
  installed: boolean;
  /** The user just came back from GitHub. */
  returned: boolean;
  /** A member's request waits for an owner on GitHub. */
  waiting: boolean;
  /** A kept access token reaches GitLab repositories. */
  gitLabConnected: boolean;
  onGitHub: () => void;
  onGitLab: () => void;
  onClose: () => void;
};

export const GitProviderStep = ({
  gitHubAvailable,
  installed,
  returned,
  waiting,
  gitLabConnected,
  onGitHub,
  onGitLab,
  onClose,
}: Props) => {
  const { t } = useTranslate();
  const gitHub = useGoToGitHub();

  function chooseGitHub() {
    if (installed) {
      onGitHub();
      return;
    }
    // Signing in again would come straight back: GitHub has no repository to offer yet.
    if (returned) {
      gitHub.changeAccess();
      return;
    }
    gitHub.signIn();
  }

  return (
    <>
      <StyledContent>
        <Typography color="text.secondary">
          {t('git_connect_provider_question')}
        </Typography>
        <StyledProviders>
          <StyledProvider
            type="button"
            disabled={gitHub.isLoading || !gitHubAvailable}
            onClick={chooseGitHub}
            data-cy="git-connect-github-button"
          >
            <GitHub width={22} height={22} />
            <StyledName>GitHub</StyledName>
            {!gitHubAvailable && (
              <StyledBadge data-cy="git-connect-provider-unavailable">
                {t('git_connect_provider_not_set_up')}
              </StyledBadge>
            )}
            {installed && (
              <StyledInstalled data-cy="git-connect-provider-installed">
                {t('git_connect_provider_installed')}
              </StyledInstalled>
            )}
          </StyledProvider>
          <StyledProvider
            type="button"
            onClick={onGitLab}
            data-cy="git-connect-gitlab-button"
          >
            <GitLab width={22} height={22} />
            <StyledName>GitLab</StyledName>
            {gitLabConnected && (
              <StyledInstalled data-cy="git-connect-provider-connected">
                {t('git_connect_provider_connected')}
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
              <StyledBadge>{t('git_connect_provider_soon')}</StyledBadge>
            </StyledProvider>
          ))}
        </StyledProviders>
        {returned && !installed && (
          <StyledHelp data-cy="git-connect-install-hint">
            <T
              keyName="git_connect_install_hint"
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
