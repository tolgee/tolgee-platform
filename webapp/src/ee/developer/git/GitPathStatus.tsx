import { ReactNode } from 'react';
import { Box, CircularProgress, styled } from '@mui/material';
import { T } from '@tolgee/react';
import { AlertCircle, CheckCircle } from '@untitled-ui/icons-react';

import { components } from 'tg.service/apiSchema.generated';

import { gitPathExamples } from 'tg.ee.module/developer/git/gitFormats';

type PathCheckModel = components['schemas']['GitPathCheckModel'];

const StyledStatus = styled('div')`
  display: flex;
  align-items: flex-start;
  gap: ${({ theme }) => theme.spacing(1.5)};
  min-height: 20px;
  ${({ theme }) => theme.typography.body2};
`;

const StyledIcon = styled('span')`
  display: flex;
  flex: none;
  align-items: center;
  height: 20px;
`;

type Props = {
  branch: string;
  check: PathCheckModel | undefined;
  checking: boolean;
  /** The extension of the chosen format, without the dot. */
  extension: string;
};

export const GitPathStatus = ({
  branch,
  check,
  checking,
  extension,
}: Props) => {
  const found = !checking && check?.status === 'FOUND';
  return (
    <StyledStatus
      role="status"
      data-cy="git-connect-path-status"
      data-cy-status={checking ? 'CHECKING' : check?.status}
    >
      <StyledIcon>
        {checking && <CircularProgress size={16} />}
        {found && (
          <Box component={CheckCircle} width={20} color="success.main" />
        )}
        {!checking && !found && check && (
          <Box component={AlertCircle} width={20} color="warning.main" />
        )}
      </StyledIcon>
      <span>
        {checking ? (
          <T
            keyName="git_connect_path_checking"
            defaultValue="Checking <b>{branch}</b>…"
            params={{ branch, b: <b /> }}
          />
        ) : (
          check && (
            <Message branch={branch} check={check} extension={extension} />
          )
        )}
      </span>
    </StyledStatus>
  );
};

const Message = ({
  branch,
  check,
  extension,
}: {
  branch: string;
  check: PathCheckModel;
  extension: string;
}) => {
  const creates = (
    <T
      keyName="git_connect_path_creates"
      defaultValue="The first push creates <b>{count, plural, one {# file} other {# files}}</b> (e.g. {example})."
      params={{
        count: check.newFiles,
        example: check.exampleFileName,
        b: <b />,
      }}
    />
  );
  const messages: Record<PathCheckModel['status'], ReactNode> = {
    FOUND: (
      <>
        <T
          keyName="git_connect_path_found"
          defaultValue="Found <b>{count, plural, one {# file} other {# files}}</b> on <b>{branch}</b> (e.g. {example})."
          params={{
            count: check.foundFiles,
            branch,
            example: check.exampleFileName,
            b: <b />,
          }}
        />
        {check.newFiles > 0 && (
          <>
            {' '}
            <T
              keyName="git_connect_path_adds"
              defaultValue="The first push adds <b>{count, plural, one {# more} other {# more}}</b>."
              params={{ count: check.newFiles, b: <b /> }}
            />
          </>
        )}
      </>
    ),
    NEW: (
      <>
        <T
          keyName="git_connect_path_new"
          defaultValue="No files there on <b>{branch}</b> yet."
          params={{ branch, b: <b /> }}
        />{' '}
        {creates}
      </>
    ),
    OTHER_NAMES: (
      <>
        <T
          keyName="git_connect_path_other_names"
          defaultValue="Files there have other names (e.g. {example})."
          params={{ example: check.otherFileName }}
        />{' '}
        {creates}
      </>
    ),
    EMPTY: (
      <T
        keyName="git_connect_path_enter"
        defaultValue="Enter a translation file, or the folder for new files."
      />
    ),
    NO_LANGUAGE: (
      <T
        keyName="git_connect_path_no_language"
        defaultValue="The file name needs the language (e.g. {example})."
        params={{ example: gitPathExamples(extension).file }}
      />
    ),
    AMBIGUOUS: (
      <T
        keyName="git_connect_path_two_languages"
        defaultValue="The path has two languages. Enter a file with one, or write the pattern with {placeholder}."
        params={{ placeholder: '{languageTag}' }}
      />
    ),
    NEEDS_NAMESPACE: (
      <T
        keyName="git_connect_path_needs_namespace"
        defaultValue="This project has more than one namespace. Enter a folder, or a file in a folder per namespace (e.g. {example})."
        params={{ example: gitPathExamples(extension).namespaced }}
      />
    ),
    WRONG_EXTENSION: (
      <T
        keyName="git_connect_path_wrong_extension"
        defaultValue="The file needs the extension {extension}."
        params={{ extension: `.${extension}` }}
      />
    ),
    INVALID: (
      <T
        keyName="git_connect_path_invalid"
        defaultValue="This path cannot be used. Enter a translation file or a folder inside the repository."
      />
    ),
    CANNOT_LIST: (
      <T
        keyName="git_connect_path_cannot_list"
        defaultValue="The files of this repository could not be listed. The path is used as typed."
      />
    ),
  };
  return <>{messages[check.status]}</>;
};
