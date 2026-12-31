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
              params={{ count: check.newFiles, b: <b /> }}
            />
          </>
        )}
      </>
    ),
    NEW: (
      <>
        <T keyName="git_connect_path_new" params={{ branch, b: <b /> }} />{' '}
        {creates}
      </>
    ),
    OTHER_NAMES: (
      <>
        <T
          keyName="git_connect_path_other_names"
          params={{ example: check.otherFileName }}
        />{' '}
        {creates}
      </>
    ),
    EMPTY: <T keyName="git_connect_path_enter" />,
    NO_LANGUAGE: (
      <T
        keyName="git_connect_path_no_language"
        params={{ example: gitPathExamples(extension).file }}
      />
    ),
    AMBIGUOUS: (
      <T
        keyName="git_connect_path_two_languages"
        params={{ placeholder: '{languageTag}' }}
      />
    ),
    NEEDS_NAMESPACE: (
      <T
        keyName="git_connect_path_needs_namespace"
        params={{ example: gitPathExamples(extension).namespaced }}
      />
    ),
    WRONG_EXTENSION: (
      <T
        keyName="git_connect_path_wrong_extension"
        params={{ extension: `.${extension}` }}
      />
    ),
    INVALID: <T keyName="git_connect_path_invalid" />,
    CANNOT_LIST: <T keyName="git_connect_path_cannot_list" />,
  };
  return <>{messages[check.status]}</>;
};
