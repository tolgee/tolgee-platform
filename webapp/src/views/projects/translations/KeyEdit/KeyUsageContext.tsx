import { Box, Button, IconButton, styled, Typography } from '@mui/material';
import { Plus, XClose } from '@untitled-ui/icons-react';
import { useTranslate } from '@tolgee/react';
import { FieldArray, useFormikContext } from 'formik';

import { TextField } from 'tg.component/common/form/fields/TextField';
import { KeyFormType } from 'tg.views/projects/translations/KeyEdit/types';
import {
  USAGE_CONTEXT_COMPONENT_MAX_LENGTH,
  USAGE_CONTEXT_DESCRIPTION_MAX_LENGTH,
  USAGE_CONTEXT_MAX_ITEMS,
} from 'tg.views/projects/translations/KeyEdit/usageContextLimits';

const REMOVE_BUTTON_COLUMN_WIDTH = '34px';
const COLUMNS = `minmax(0, 1fr) minmax(0, 2fr) ${REMOVE_BUTTON_COLUMN_WIDTH}`;

const StyledHeader = styled('div')`
  display: grid;
  grid-template-columns: ${COLUMNS};
  gap: ${({ theme }) => theme.spacing(0, 1.5)};
  padding: ${({ theme }) => theme.spacing(0.5, 0, 0.75)};
  margin-bottom: ${({ theme }) => theme.spacing(1)};
  border-bottom: 1px solid ${({ theme }) => theme.palette.divider1};
  font-size: ${({ theme }) => theme.typography.caption.fontSize};
  font-weight: ${({ theme }) => theme.typography.fontWeightMedium};
  color: ${({ theme }) => theme.palette.text.secondary};

  ${({ theme }) => theme.breakpoints.down('sm')} {
    display: none;
  }
`;

const StyledRow = styled('div')`
  display: grid;
  grid-template-columns: ${COLUMNS};
  gap: ${({ theme }) => theme.spacing(0, 1.5)};
  align-items: start;

  & label {
    display: none;
  }

  ${({ theme }) => theme.breakpoints.down('sm')} {
    grid-template-columns: minmax(0, 1fr) ${REMOVE_BUTTON_COLUMN_WIDTH};

    & label {
      display: block;
    }

    & > :nth-of-type(2) {
      grid-column: 1;
      grid-row: 2;
    }

    & > :nth-of-type(1) .MuiFormControl-root {
      min-height: 0px;
      margin-bottom: ${({ theme }) => theme.spacing(1)};
    }

    & + & {
      border-top: 1px solid ${({ theme }) => theme.palette.divider1};
      margin-top: ${({ theme }) => theme.spacing(1)};
      padding-top: ${({ theme }) => theme.spacing(2)};
    }
  }
`;

const StyledRemove = styled(IconButton)`
  margin-top: 3px;

  ${({ theme }) => theme.breakpoints.down('sm')} {
    margin-top: 26px;
  }
`;

export const KeyUsageContext = () => {
  const { t } = useTranslate();
  const { values } = useFormikContext<KeyFormType>();

  return (
    <Box data-cy="key-edit-usage-context">
      <Typography fontWeight="bold">
        {t('key_edit_modal_usage_context', 'Used in')}
      </Typography>

      <Typography variant="body2" mb={1}>
        {t(
          'key_edit_modal_usage_context_hint',
          'Where this text appears in the app. The AI translator uses it as context. Coding agents usually fill it in when they create the key.'
        )}
      </Typography>

      <FieldArray name="usageContext">
        {({ push, remove }) => (
          <Box display="grid" gap={0.5}>
            {values.usageContext.length > 0 && (
              <StyledHeader>
                <span>
                  {t(
                    'key_edit_modal_usage_context_component_label',
                    'Component'
                  )}
                </span>
                <span>
                  {t(
                    'key_edit_modal_usage_context_description_label',
                    'What it is about'
                  )}
                </span>
              </StyledHeader>
            )}
            {values.usageContext.map((_, index) => (
              <StyledRow key={index} data-cy="key-edit-usage-context-item">
                <TextField
                  name={`usageContext.${index}.component`}
                  size="small"
                  label={t(
                    'key_edit_modal_usage_context_component_label',
                    'Component'
                  )}
                  placeholder={t(
                    'key_edit_modal_usage_context_component_placeholder',
                    'CheckoutSummary'
                  )}
                  inputProps={{
                    maxLength: USAGE_CONTEXT_COMPONENT_MAX_LENGTH,
                    'data-cy': 'key-edit-usage-context-component',
                  }}
                />
                <TextField
                  name={`usageContext.${index}.description`}
                  size="small"
                  multiline
                  label={t(
                    'key_edit_modal_usage_context_description_label',
                    'What it is about'
                  )}
                  placeholder={t(
                    'key_edit_modal_usage_context_description_placeholder',
                    'Order total box on the last checkout step'
                  )}
                  inputProps={{
                    maxLength: USAGE_CONTEXT_DESCRIPTION_MAX_LENGTH,
                    'data-cy': 'key-edit-usage-context-description',
                  }}
                />
                <StyledRemove
                  size="small"
                  onClick={() => remove(index)}
                  aria-label={t(
                    'key_edit_modal_usage_context_remove',
                    'Remove component'
                  )}
                  data-cy="key-edit-usage-context-remove"
                >
                  <XClose width={20} height={20} />
                </StyledRemove>
              </StyledRow>
            ))}
            <Box>
              <Button
                size="small"
                color="primary"
                startIcon={<Plus width={18} height={18} />}
                disabled={values.usageContext.length >= USAGE_CONTEXT_MAX_ITEMS}
                onClick={() => push({ component: '', description: '' })}
                data-cy="key-edit-usage-context-add"
              >
                {t('key_edit_modal_usage_context_add', 'Add component')}
              </Button>
            </Box>
          </Box>
        )}
      </FieldArray>
    </Box>
  );
};
