import { useState } from 'react';
import { Box, IconButton, MenuItem, styled } from '@mui/material';
import { useTranslate } from '@tolgee/react';
import { ChevronDown, ChevronUp } from '@untitled-ui/icons-react';

import { Select } from 'tg.component/common/form/fields/Select';
import { TextField } from 'tg.component/common/form/fields/TextField';
import { LabelHint } from 'tg.component/common/LabelHint';
import { components } from 'tg.service/apiSchema.generated';
import { LanguageSelector } from 'tg.views/projects/export/components/LanguageSelector';
import { StateSelector } from 'tg.views/projects/export/components/StateSelector';
import { TagsSelector } from 'tg.views/projects/export/components/TagsSelector';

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

const StyledWide = styled('div')`
  grid-column: 1 / span 2;
`;

type Props = {
  languages: components['schemas']['LanguageModel'][];
};

/** Uses the export form's fields: `languages`, `states`, `tagsIn` and `tagsNotIn`. */
export const GitAdvancedSettings = ({ languages }: Props) => {
  const { t } = useTranslate();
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
          <LanguageSelector languages={languages} />
          <StateSelector />
          <StyledWide>
            <TagsSelector />
          </StyledWide>
          <Select
            name="pushKeys"
            label={
              <LabelHint
                title={t(
                  'git_connect_keys_hint',
                  "With the second option, a key that is not in the repository's base language file is skipped."
                )}
              >
                {t('git_connect_keys', 'Keys')}
              </LabelHint>
            }
            minHeight={false}
            data-cy="git-connect-keys-select"
          >
            <MenuItem
              value="ALL"
              data-cy="git-connect-keys-item"
              data-cy-keys="ALL"
            >
              {t('git_connect_keys_all', 'Push all keys')}
            </MenuItem>
            <MenuItem
              value="EXISTING"
              data-cy="git-connect-keys-item"
              data-cy-keys="EXISTING"
            >
              {t('git_connect_keys_existing', 'Only update existing keys')}
            </MenuItem>
          </Select>
          <TextField
            name="commitMessage"
            label={t('git_connect_commit_message', 'Commit message/PR title')}
            minHeight={false}
            data-cy="git-connect-commit-message"
          />
        </StyledFields>
      )}
    </Box>
  );
};
