import { useState } from 'react';
import { Button, DialogActions, DialogContent, styled } from '@mui/material';
import { T, useTranslate } from '@tolgee/react';
import { Formik } from 'formik';
import { useQueryClient } from 'react-query';

import LoadingButton from 'tg.component/common/form/LoadingButton';
import { Validation } from 'tg.constants/GlobalValidationSchema';
import { useProject } from 'tg.hooks/useProject';
import { useMessage } from 'tg.hooks/useSuccessMessage';
import { components } from 'tg.service/apiSchema.generated';
import { matchUrlPrefix, useApiMutation } from 'tg.service/http/useQueryApi';

import { GitProviderType } from 'tg.ee.module/developer/git/gitConnect';
import { GitConnectFields } from 'tg.ee.module/developer/git/GitConnectFields';
import { GitConnectValues } from 'tg.ee.module/developer/git/gitConnectValues';
import { useDisconnect } from 'tg.ee.module/developer/git/gitDisconnect';
import {
  findGitFormat,
  GIT_FORMATS,
} from 'tg.ee.module/developer/git/gitFormats';
import { confirmPushMethod } from 'tg.ee.module/developer/git/GitPushMethodField';
import { GitFilesStatus } from 'tg.ee.module/developer/git/GitTranslationFiles';

type RepositoryModel = components['schemas']['GitAvailableRepositoryModel'];
type ConnectionModel = components['schemas']['GitRepositoryConnectionModel'];
type LanguageModel = components['schemas']['LanguageModel'];
type SettingsRequest =
  components['schemas']['GitRepositoryConnectionSettingsRequest'];

const LIST_URL = '/v2/projects/{projectId}/git-repositories';
const DEFAULT_FORMAT = 'generic_structured_json';

const StyledContent = styled(DialogContent)`
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: ${({ theme }) => theme.spacing(2.5, 3)};
  margin-top: ${({ theme }) => theme.spacing(1)};
  width: 85vw;
  max-width: 700px;
`;

type Props = {
  provider: GitProviderType;
  /** The repositories to choose from. Not used when a connection is edited. */
  repositories: RepositoryModel[];
  languages: LanguageModel[];
  /** The connection to edit. Without it the form connects a repository. */
  connection?: ConnectionModel;
  /** A member's request waits for an owner on GitHub. */
  waiting: boolean;
  /** How many access tokens were added from this form. The Repository list opens after each. */
  tokensAdded: number;
  onBack: () => void;
  onAddToken: () => void;
  onChangeToken: () => void;
  onClose: () => void;
};

export const GitConnectForm = ({
  provider,
  repositories,
  languages,
  connection,
  waiting,
  tokensAdded,
  onBack,
  onAddToken,
  onChangeToken,
  onClose,
}: Props) => {
  const { t } = useTranslate();
  const project = useProject();
  const messaging = useMessage();
  const queryClient = useQueryClient();
  const allLanguages = languages.map((language) => language.tag);
  const [files, setFiles] = useState<GitFilesStatus>({
    ready: false,
    noFiles: false,
  });
  const disconnect = useDisconnect(connection, onClose);

  const createMutation = useApiMutation({
    url: '/v2/projects/{projectId}/git-repositories',
    method: 'post',
    invalidatePrefix: LIST_URL,
  });

  const updateMutation = useApiMutation({
    url: '/v2/projects/{projectId}/git-repositories/{connectionId}',
    method: 'put',
    invalidatePrefix: LIST_URL,
  });

  const defaultRow = connection?.branches.find((b) => !b.tolgeeBranchId);

  const branchMutation = useApiMutation({
    url: '/v2/projects/{projectId}/git-repositories/{connectionId}/branches/{branchMappingId}',
    method: 'put',
    invalidatePrefix: LIST_URL,
  });

  const initialValues: GitConnectValues = {
    repositoryId: connection?.repositoryId ?? '',
    accessTokenId: connection?.accessToken?.id,
    gitBranch: defaultRow?.gitBranch ?? '',
    pushMethod: defaultRow?.pushMethod ?? 'PULL_REQUEST',
    path: connection?.path ?? '',
    format:
      (connection &&
        findGitFormat(connection.format, connection.structureDelimiter)?.id) ||
      DEFAULT_FORMAT,
    pushSchedule: connection?.pushSchedule ?? 'QUIET',
    commitMessage: connection?.commitMessage ?? 'i18n: update translations',
    // A language that left the project since is not kept: the server would refuse it.
    languages:
      connection?.languages?.filter((tag) => allLanguages.includes(tag)) ??
      allLanguages,
    states: connection?.filterState ?? ['TRANSLATED', 'REVIEWED'],
    tagsIn: connection?.filterTagIn ?? [],
    tagsNotIn: connection?.filterTagNotIn ?? [],
    pushKeys: connection?.pushKeys ?? 'ALL',
  };

  function settingsOf(values: GitConnectValues): SettingsRequest {
    const format = GIT_FORMATS.find((f) => f.id === values.format)!;
    // A format or a delimiter the list does not offer, set through the API, stays as it is stored.
    const keepsStoredFormat =
      connection !== undefined && values.format === initialValues.format;
    const everyLanguage = allLanguages.every((tag) =>
      values.languages.includes(tag)
    );
    return {
      path: values.path,
      commitMessage: values.commitMessage,
      pushSchedule: values.pushSchedule,
      format: keepsStoredFormat ? connection.format : format.format,
      structureDelimiter: keepsStoredFormat
        ? connection.structureDelimiter ?? ''
        : format.defaultStructureDelimiter ?? '',
      // Every language means "all", so a language added to the project later is pushed too.
      languages: everyLanguage ? undefined : values.languages,
      filterState: values.states,
      filterTagIn: values.tagsIn,
      filterTagNotIn: values.tagsNotIn,
      pushKeys: values.pushKeys,
    };
  }

  /** The push method belongs to the default branch of the repository, not to its settings. */
  async function saveMethod(
    connection: ConnectionModel,
    values: GitConnectValues
  ) {
    if (!defaultRow || values.pushMethod === defaultRow.pushMethod) return;
    await branchMutation.mutateAsync({
      path: {
        projectId: project.id,
        connectionId: connection.id,
        branchMappingId: defaultRow.id,
      },
      content: {
        'application/json': {
          gitBranch: defaultRow.gitBranch,
          pushMethod: values.pushMethod,
        },
      },
    });
  }

  async function saveEdited(
    connection: ConnectionModel,
    values: GitConnectValues
  ) {
    const saveSettings = () =>
      updateMutation.mutateAsync({
        path: { projectId: project.id, connectionId: connection.id },
        content: { 'application/json': settingsOf(values) },
      });
    const plansFirstPush =
      !defaultRow?.lastPushedAt &&
      connection.pushSchedule === 'MANUAL' &&
      values.pushSchedule !== 'MANUAL';
    // The settings can be refused, and a new method can close the open pull request, so the
    // settings go first. But they also start the first push, which must not use the old method.
    if (plansFirstPush) {
      await saveMethod(connection, values);
      await saveSettings();
      return;
    }
    await saveSettings();
    await saveMethod(connection, values);
  }

  /**
   * The list that is being loaded since the first of the two requests does not know the second one,
   * and a refresh would only wait for it. With the old values the dialog would offer them again.
   */
  async function refreshList() {
    await queryClient.cancelQueries(matchUrlPrefix(LIST_URL));
    await queryClient.invalidateQueries(matchUrlPrefix(LIST_URL));
  }

  function save(values: GitConnectValues, onSettled: () => void) {
    if (connection) {
      saveEdited(connection, values)
        .then(refreshList)
        .then(() => {
          onClose();
          messaging.success(<T keyName="git_edit_success" />);
        })
        // The failed request has shown its error.
        .catch(() => undefined)
        .finally(onSettled);
      return;
    }
    createMutation.mutate(
      {
        path: { projectId: project.id },
        content: {
          'application/json': {
            ...settingsOf(values),
            provider,
            accessTokenId: values.accessTokenId,
            repositoryId: Number(values.repositoryId),
            gitBranch: values.gitBranch,
            pushMethod: values.pushMethod,
          },
        },
      },
      {
        onSuccess() {
          onClose();
          messaging.success(<T keyName="git_connect_success" />);
        },
        onSettled,
      }
    );
  }

  return (
    <Formik<GitConnectValues>
      initialValues={initialValues}
      validationSchema={Validation.GIT_CONNECT_FORM}
      validateOnBlur={false}
      onSubmit={(values, actions) => {
        const done = () => actions.setSubmitting(false);
        confirmPushMethod(
          provider,
          defaultRow,
          values.pushMethod,
          () => save(values, done),
          done
        );
      }}
    >
      {({ handleSubmit, isSubmitting, values }) => (
        <>
          <StyledContent>
            <GitConnectFields
              provider={provider}
              repositories={repositories}
              languages={languages}
              connection={connection}
              waiting={waiting}
              tokensAdded={tokensAdded}
              onAddToken={onAddToken}
              onChangeToken={onChangeToken}
              noFiles={files.noFiles}
              onFilesStatusChange={setFiles}
            />
          </StyledContent>
          <DialogActions>
            {connection && (
              <Button
                onClick={disconnect}
                variant="outlined"
                sx={{ mr: 'auto' }}
                data-cy="git-disconnect-button"
              >
                <T keyName="git_disconnect_button" />
              </Button>
            )}
            {!connection && (
              <Button
                onClick={onBack}
                sx={{ mr: 'auto' }}
                data-cy="git-connect-back"
              >
                {t('git_connect_back')}
              </Button>
            )}
            <Button onClick={onClose} data-cy="git-connect-cancel">
              {t('global_cancel_button')}
            </Button>
            <LoadingButton
              onClick={() => handleSubmit()}
              color="primary"
              variant="contained"
              loading={isSubmitting}
              disabled={!files.ready || values.languages.length === 0}
              data-cy="git-connect-save"
            >
              {connection ? t('global_form_save') : t('git_connect_save')}
            </LoadingButton>
          </DialogActions>
        </>
      )}
    </Formik>
  );
};
