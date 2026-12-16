import { useState } from 'react';
import {
  Button,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  Link,
  styled,
} from '@mui/material';
import { T, useTranslate } from '@tolgee/react';
import { Server01 } from '@untitled-ui/icons-react';

import LoadingButton from 'tg.component/common/form/LoadingButton';
import { FieldLabel } from 'tg.component/FormField';
import { TextField } from 'tg.component/common/TextField';
import { GitLab } from 'tg.component/CustomIcons';
import { useProject } from 'tg.hooks/useProject';
import { useMessage } from 'tg.hooks/useSuccessMessage';
import { useApiMutation } from 'tg.service/http/useQueryApi';
import { useErrorTranslation } from 'tg.translationTools/useErrorTranslation';

import { StyledHelp } from 'tg.ee.module/developer/git/GitConnectHelp';
import { StyledProvider } from 'tg.ee.module/developer/git/GitProviderStep';

const TOKEN_DOCS = 'https://docs.gitlab.com/security/tokens/';

const StyledContent = styled(DialogContent)`
  display: grid;
  gap: ${({ theme }) => theme.spacing(2.5)};
  width: 85vw;
  max-width: 560px;
`;

const StyledInstances = styled('div')`
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: ${({ theme }) => theme.spacing(1.5)};
`;

const StyledInstance = styled(StyledProvider)`
  &[aria-checked='true'] {
    border-color: ${({ theme }) => theme.palette.primary.main};
    box-shadow: inset 0 0 0 1px ${({ theme }) => theme.palette.primary.main};
  }
`;

const StyledName = styled('span')`
  flex: 1;
`;

type Props = {
  /** The kept token to replace. Without it a token is added. */
  changedTokenId?: number;
  /** A token is added from the Connect form, for a repository no kept token reaches. */
  another?: boolean;
  /** Missing when there is nothing behind the step to go back to. */
  onBack?: () => void;
  onClose: () => void;
  onDone: () => void;
};

/** GitLab has no app to install, so access is a token entered here. */
export const GitLabTokenStep = ({
  changedTokenId,
  another,
  onBack,
  onClose,
  onDone,
}: Props) => {
  const { t } = useTranslate();
  const project = useProject();
  const messaging = useMessage();
  const translateError = useErrorTranslation();
  const [selfManaged, setSelfManaged] = useState(false);
  const [url, setUrl] = useState('');
  const [token, setToken] = useState('');
  const [error, setError] = useState<string>();

  const addMutation = useApiMutation({
    url: '/v2/projects/{projectId}/git-integration/gitlab/tokens',
    method: 'post',
    invalidatePrefix: '/v2/projects/{projectId}/git-integration/gitlab',
    // Said under the field that has to be corrected.
    fetchOptions: { disableAutoErrorHandle: true },
  });

  const changeMutation = useApiMutation({
    url: '/v2/projects/{projectId}/git-integration/gitlab/tokens/{accessTokenId}',
    method: 'put',
    // The repositories show the name and the expiry of their token.
    invalidatePrefix: [
      '/v2/projects/{projectId}/git-integration/gitlab',
      '/v2/projects/{projectId}/git-repositories',
    ],
    fetchOptions: { disableAutoErrorHandle: true },
  });

  const isChange = changedTokenId !== undefined;

  function submit() {
    setError(undefined);
    if (isChange) {
      changeMutation.mutate(
        {
          path: { projectId: project.id, accessTokenId: changedTokenId },
          content: { 'application/json': { token } },
        },
        {
          onSuccess() {
            messaging.success(<T keyName="git_gitlab_token_changed" />);
            onDone();
          },
          onError: showError,
        }
      );
      return;
    }
    addMutation.mutate(
      {
        path: { projectId: project.id },
        content: {
          'application/json': {
            token,
            url: selfManaged ? url : undefined,
          },
        },
      },
      {
        onSuccess() {
          if (another) {
            messaging.success(<T keyName="git_gitlab_token_added" />);
          }
          onDone();
        },
        onError: showError,
      }
    );
  }

  function showError(e: { code?: string }) {
    setError(e.code);
    const shownAtField =
      e.code === 'git_access_token_rejected' || e.code === 'url_not_valid';
    if (!shownAtField) {
      messaging.error(translateError(e.code ?? ''));
    }
  }

  function submitLabel() {
    if (isChange) {
      return t('global_form_save');
    }
    if (another) {
      return t('global_add_button');
    }
    return t('git_gitlab_token_continue');
  }

  const isSubmitting = addMutation.isLoading || changeMutation.isLoading;
  const canSubmit =
    Boolean(token.trim()) && (!selfManaged || Boolean(url.trim()));
  const urlInvalid = error === 'url_not_valid';
  const rejected = error === 'git_access_token_rejected';

  return (
    <>
      <StyledContent>
        {!isChange && (
          <div>
            <FieldLabel>{t('git_gitlab_instance')}</FieldLabel>
            <StyledInstances
              role="radiogroup"
              aria-label={t('git_gitlab_instance')}
            >
              <StyledInstance
                type="button"
                role="radio"
                aria-checked={!selfManaged}
                onClick={() => setSelfManaged(false)}
                data-cy="git-gitlab-instance"
                data-cy-instance="cloud"
              >
                <GitLab width={22} height={22} />
                <StyledName>GitLab.com</StyledName>
              </StyledInstance>
              <StyledInstance
                type="button"
                role="radio"
                aria-checked={selfManaged}
                onClick={() => setSelfManaged(true)}
                data-cy="git-gitlab-instance"
                data-cy-instance="self-managed"
              >
                <Server01 width={22} height={22} />
                <StyledName>{t('git_gitlab_instance_self_managed')}</StyledName>
              </StyledInstance>
            </StyledInstances>
          </div>
        )}
        {!isChange && selfManaged && (
          <TextField
            label={t('git_gitlab_url')}
            placeholder="https://gitlab.example.com"
            value={url}
            onChange={(e) => setUrl(e.target.value)}
            error={urlInvalid}
            helperText={urlInvalid && t('git_gitlab_url_invalid')}
            minHeight={false}
            data-cy="git-gitlab-url"
          />
        )}
        {/* Outside a form of its own, Firefox takes the field before it, the repository in the form
            behind this dialog, for a username and offers saved logins there. */}
        <form
          onSubmit={(e) => {
            e.preventDefault();
            e.stopPropagation();
            if (canSubmit && !isSubmitting) submit();
          }}
        >
          <TextField
            label={t('git_gitlab_token')}
            type="password"
            // Browsers ignore "off" here and fill in the user's saved password.
            autoComplete="new-password"
            placeholder={isChange ? '•'.repeat(20) : undefined}
            value={token}
            onChange={(e) => setToken(e.target.value)}
            error={rejected}
            helperText={rejected && translateError('git_access_token_rejected')}
            minHeight={false}
            data-cy="git-gitlab-token"
          />
          <StyledHelp sx={{ mt: 0.5 }}>
            <T
              keyName="git_gitlab_token_help"
              params={{
                link: (
                  <Link href={TOKEN_DOCS} target="_blank" rel="noreferrer" />
                ),
              }}
            />
          </StyledHelp>
          <StyledHelp sx={{ mt: 0.5 }}>
            {isChange
              ? t('git_gitlab_token_replaces')
              : t('git_gitlab_token_kept')}
          </StyledHelp>
        </form>
      </StyledContent>
      <DialogActions>
        {onBack && (
          <Button
            onClick={onBack}
            sx={{ mr: 'auto' }}
            data-cy="git-gitlab-token-back"
          >
            {t('git_connect_back')}
          </Button>
        )}
        <Button onClick={onClose} data-cy="git-gitlab-token-cancel">
          {t('global_cancel_button')}
        </Button>
        <LoadingButton
          onClick={submit}
          color="primary"
          variant="contained"
          loading={isSubmitting}
          disabled={!canSubmit}
          data-cy="git-gitlab-token-submit"
        >
          {submitLabel()}
        </LoadingButton>
      </DialogActions>
    </>
  );
};

/**
 * The token step over what it was opened from: to add a token for a repository no kept one
 * reaches, or to replace a kept one. Cancel closes only this dialog.
 */
export const GitLabTokenDialog = (props: Props) => {
  const { t } = useTranslate();
  return (
    <Dialog
      open
      onClose={props.onClose}
      maxWidth="md"
      data-cy="git-gitlab-token-dialog"
    >
      <DialogTitle>
        {props.changedTokenId !== undefined
          ? t('git_gitlab_change_token_title')
          : t('git_gitlab_add_token_title')}
      </DialogTitle>
      <GitLabTokenStep {...props} />
    </Dialog>
  );
};
