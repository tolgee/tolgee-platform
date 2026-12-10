import { KeyboardEvent, useRef, useState } from 'react';
import { Autocomplete, Box, styled, Tooltip } from '@mui/material';
import { T, useTranslate } from '@tolgee/react';
import { HelpCircle } from '@untitled-ui/icons-react';
import { useFormikContext } from 'formik';
import { useDebounce } from 'use-debounce';

import { TextField } from 'tg.component/common/TextField';
import { useProject } from 'tg.hooks/useProject';
import { components } from 'tg.service/apiSchema.generated';
import { useApiQuery } from 'tg.service/http/useQueryApi';

import {
  GitRepositoryTarget,
  gitRepositoryQuery,
} from 'tg.ee.module/developer/git/gitConnect';
import { MONOSPACE } from 'tg.ee.module/developer/git/GitFileDiff';

type SuggestionModel = components['schemas']['GitPathSuggestionModel'];

export const StyledLabel = styled('span')`
  display: inline-flex;
  align-items: center;
  gap: ${({ theme }) => theme.spacing(0.5)};
`;

const StyledCode = styled('span')`
  font-family: ${MONOSPACE};
  white-space: nowrap;
`;

const StyledExamples = styled('div')`
  display: grid;
  grid-template-columns: auto 1fr;
  gap: ${({ theme }) => theme.spacing(0.75, 1.75)};
  align-items: baseline;
  margin-top: ${({ theme }) => theme.spacing(1)};
`;

const StyledOption = styled('li')`
  display: flex;
  gap: ${({ theme }) => theme.spacing(2)};
  justify-content: space-between;
  white-space: nowrap;
`;

const StyledNote = styled('span')`
  ${({ theme }) => theme.typography.caption};
  color: ${({ theme }) => theme.palette.text.secondary};
`;

type Props = {
  repository: GitRepositoryTarget;
  branch: string;
  /** False when the files of the repository could not be listed, so there is nothing to suggest. */
  suggest: boolean;
};

export const GitPathField = ({ repository, branch, suggest }: Props) => {
  const { t } = useTranslate();
  const project = useProject();
  const { values, setFieldValue } = useFormikContext<{ path: string }>();
  const [open, setOpen] = useState(false);
  const [typed] = useDebounce(values.path, 200);
  const highlighted = useRef<SuggestionModel | null>(null);
  const keepOpen = useRef(false);

  const suggestionsLoadable = useApiQuery({
    url: '/v2/projects/{projectId}/git-integration/available-repositories/{repositoryId}/path-suggestions',
    method: 'get',
    path: { projectId: project.id, repositoryId: repository.repositoryId },
    query: { ...gitRepositoryQuery(repository), branch, path: typed },
    options: { enabled: suggest && open, keepPreviousData: true },
    fetchOptions: { disableAutoErrorHandle: true },
  });
  const suggestions = suggestionsLoadable.data ?? [];
  const listOpen = open && suggestions.length > 0;

  function pick(suggestion: SuggestionModel) {
    setFieldValue('path', suggestion.path);
    keepOpen.current = suggestion.folder;
  }

  function handleKeyDown(event: KeyboardEvent) {
    const option = highlighted.current;
    if (event.key !== 'Tab' || !listOpen || !option) return;
    if (!suggestions.includes(option)) return;
    event.preventDefault();
    pick(option);
    setOpen(keepOpen.current);
    keepOpen.current = false;
  }

  return (
    <Autocomplete
      freeSolo
      disableClearable
      size="small"
      options={suggestions}
      filterOptions={(options) => options}
      getOptionLabel={(option) =>
        typeof option === 'string' ? option : option.path
      }
      value={values.path}
      inputValue={values.path}
      onInputChange={(_, value, reason) => {
        if (reason === 'input') setFieldValue('path', value);
      }}
      onChange={(_, option) => {
        if (typeof option !== 'string') pick(option);
      }}
      onHighlightChange={(_, option) => {
        highlighted.current = typeof option === 'string' ? null : option;
      }}
      open={listOpen}
      onOpen={() => setOpen(true)}
      onClose={(_, reason) => {
        const stays = reason === 'selectOption' && keepOpen.current;
        keepOpen.current = false;
        setOpen(stays);
      }}
      onKeyDown={handleKeyDown}
      onBlur={() => setOpen(false)}
      renderOption={(props, option) => (
        <StyledOption
          {...props}
          key={option.path}
          data-cy="git-connect-path-suggestion"
          data-cy-path={option.path}
        >
          <StyledCode>{option.path}</StyledCode>
          {!option.folder && (
            <StyledNote>
              <T
                keyName="git_connect_path_suggestion_languages"
                defaultValue="{count, plural, one {# language} other {# languages}}"
                params={{ count: option.languageCount }}
              />
            </StyledNote>
          )}
        </StyledOption>
      )}
      renderInput={(params) => (
        <TextField
          {...params}
          label={
            <StyledLabel>
              {t('git_connect_path', 'Path')}
              <Tooltip
                title={<PathHelp />}
                componentsProps={{ tooltip: { sx: { maxWidth: 600, p: 1.5 } } }}
              >
                <Box
                  component="span"
                  display="inline-flex"
                  data-cy="git-connect-path-help"
                >
                  <HelpCircle width={15} height={15} />
                </Box>
              </Tooltip>
            </StyledLabel>
          }
          placeholder={t('git_connect_path_placeholder', 'e.g. {example}', {
            example: 'i18n/en.json',
          })}
          minHeight={false}
          inputProps={{ ...params.inputProps, 'data-cy': 'git-connect-path' }}
        />
      )}
    />
  );
};

const PathHelp = () => (
  <>
    <T
      keyName="git_connect_path_help"
      defaultValue="Enter one translation file, or a folder. Its language is recognised, and every other language gets a file in the same place."
    />
    <StyledExamples>
      <StyledCode>i18n/en.json</StyledCode>
      <T
        keyName="git_connect_path_help_file"
        defaultValue="One file per language: en.json, de.json, and so on."
      />
      <StyledCode>i18n/</StyledCode>
      <T
        keyName="git_connect_path_help_folder"
        defaultValue="The same, for a folder that has no files yet."
      />
      <StyledCode>i18n/app-en.json</StyledCode>
      <T
        keyName="git_connect_path_help_inside"
        defaultValue="The language inside the name: app-en.json, app-de.json."
      />
      <StyledCode>i18n/en/common.json</StyledCode>
      <T
        keyName="git_connect_path_help_language_folder"
        defaultValue="A folder per language, with a file per namespace."
      />
      <StyledCode>{'i18n/{namespace}/{languageTag}.json'}</StyledCode>
      <T
        keyName="git_connect_path_help_pattern"
        defaultValue="Any other layout, written as a pattern."
      />
    </StyledExamples>
  </>
);
