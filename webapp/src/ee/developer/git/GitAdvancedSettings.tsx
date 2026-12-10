import { useState } from 'react';
import { Box, IconButton, styled } from '@mui/material';
import { useTranslate } from '@tolgee/react';
import { ChevronDown, ChevronUp } from '@untitled-ui/icons-react';
import { useFormikContext } from 'formik';

import { TextField } from 'tg.component/common/form/fields/TextField';
import { KeysFilterField } from 'tg.component/KeysFilterField';
import { LanguagesFilterField } from 'tg.component/LanguagesFilterField';
import { components } from 'tg.service/apiSchema.generated';
import { StateSelector } from 'tg.views/projects/export/components/StateSelector';
import { useGitProvider } from 'tg.ee.module/developer/git/gitConnect';

const StyledHeader = styled('div')`
  display: flex;
  align-items: center;
  justify-self: start;
  gap: ${({ theme }) => theme.spacing(0.5)};
  min-height: 40px;
  ${({ theme }) => theme.typography.subtitle2};
  cursor: pointer;
`;

const StyledFields = styled('div')`
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  align-items: start;
  gap: ${({ theme }) => theme.spacing(2.5, 3)};
  margin-top: ${({ theme }) => theme.spacing(0.5)};
`;

const StyledLabelledField = styled('div')`
  min-width: 0;

  & > div {
    gap: 0;
  }

  & label {
    margin-bottom: 4px;
  }
`;

type Props = {
  languages: components['schemas']['LanguageModel'][];
};

/** Uses the export form's field `states`, `languages` as tags, and `tagsIn` and `tagsNotIn` for the keys filter. */
export const GitAdvancedSettings = ({ languages }: Props) => {
  const { t } = useTranslate();
  const provider = useGitProvider();
  const { values, setFieldValue } = useFormikContext<{
    languages: string[];
    tagsIn: string[];
    tagsNotIn: string[];
  }>();
  const [open, setOpen] = useState(false);

  return (
    <Box display="grid">
      <StyledHeader
        onClick={() => setOpen(!open)}
        data-cy="git-connect-advanced-toggle"
      >
        {t('export_advanced_settings_title', 'Advanced settings')}
        <IconButton
          size="small"
          sx={{ my: -1 }}
          aria-expanded={open}
          aria-label={t('export_advanced_settings_toggle', 'Advanced settings')}
        >
          {open ? (
            <ChevronUp width={20} height={20} />
          ) : (
            <ChevronDown width={20} height={20} />
          )}
        </IconButton>
      </StyledHeader>
      {open && (
        <StyledFields>
          <StyledLabelledField>
            <LanguagesFilterField
              label={t('export_translations_languages_label')}
              languages={languages}
              value={values.languages}
              onChange={(tags) => setFieldValue('languages', tags)}
              dataCy="git-connect-languages"
            />
          </StyledLabelledField>
          <StateSelector />
          <StyledLabelledField>
            <KeysFilterField
              label={t('git_connect_filter_keys', 'Filter keys')}
              value={{
                tagIn: values.tagsIn,
                tagNotIn: values.tagsNotIn,
                namespaceIn: [],
                namespaceNotIn: [],
              }}
              onChange={(changed) => {
                if (changed.tagIn) setFieldValue('tagsIn', changed.tagIn);
                if (changed.tagNotIn)
                  setFieldValue('tagsNotIn', changed.tagNotIn);
              }}
              onlyTags
              dataCy="git-connect-keys-filter"
            />
          </StyledLabelledField>
          <TextField
            name="commitMessage"
            label={t(
              'git_connect_commit_message',
              'Commit message/{provider, select, GITLAB {MR} other {PR}} title',
              { provider }
            )}
            minHeight={false}
            data-cy="git-connect-commit-message"
          />
        </StyledFields>
      )}
    </Box>
  );
};
