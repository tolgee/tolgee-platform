import { useState } from 'react';
import { Box, Button, TextField, Typography } from '@mui/material';
import { useTranslate } from '@tolgee/react';

import { components } from 'tg.service/apiSchema.generated';
import { useApiMutation } from 'tg.service/http/useQueryApi';
import { CircledLanguageIcon } from 'tg.component/languages/CircledLanguageIcon';

type KeyModel = components['schemas']['KeyWithTranslationsModel'];
type LanguageModel = components['schemas']['LanguageModel'];

type Props = {
  projectId: number;
  keyModel: KeyModel;
  language: LanguageModel;
  editable: boolean;
};

export const EmbeddedTranslationCell = ({
  projectId,
  keyModel,
  language,
  editable,
}: Props) => {
  const { t } = useTranslate();
  const text = keyModel.translations[language.tag]?.text ?? '';
  const [draft, setDraft] = useState<string>();
  const save = useApiMutation({
    url: '/v2/projects/{projectId}/translations',
    method: 'put',
    invalidatePrefix: '/v2/projects/{projectId}/translations',
  });

  const submit = () =>
    save.mutate(
      {
        path: { projectId },
        content: {
          'application/json': {
            key: keyModel.keyName,
            namespace: keyModel.keyNamespace,
            branch: keyModel.branch,
            translations: { [language.tag]: draft ?? '' },
          },
        },
      },
      { onSuccess: () => setDraft(undefined) }
    );

  return (
    <Box
      flex="1 1 0"
      minWidth={0}
      data-cy="assistant-embedded-translations-cell"
      data-cy-language={language.tag}
    >
      <Box display="flex" alignItems="center" gap={0.5} mb={0.25}>
        <CircledLanguageIcon size={14} flag={language.flagEmoji} />
        <Typography fontSize={12} color="text.secondary">
          {language.tag}
        </Typography>
      </Box>
      {draft !== undefined ? (
        <>
          <TextField
            multiline
            fullWidth
            size="small"
            autoFocus
            value={draft}
            onChange={(e) => setDraft(e.target.value)}
            onKeyDown={(e) => {
              if (e.key === 'Enter' && (e.metaKey || e.ctrlKey)) {
                e.preventDefault();
                submit();
              }
              if (e.key === 'Escape') {
                setDraft(undefined);
              }
            }}
          />
          <Box display="flex" gap={1} mt={0.5}>
            <Button
              size="small"
              variant="contained"
              color="primary"
              disabled={save.isLoading}
              onClick={submit}
              data-cy="assistant-embedded-translations-save"
            >
              {t('assistant_embedded_translations_save', 'Save')}
            </Button>
            <Button
              size="small"
              color="inherit"
              onClick={() => setDraft(undefined)}
            >
              {t('assistant_embedded_translations_cancel', 'Cancel')}
            </Button>
          </Box>
        </>
      ) : (
        <Typography
          fontSize={14}
          whiteSpace="pre-wrap"
          sx={{
            wordBreak: 'break-word',
            cursor: editable ? 'pointer' : 'default',
            color: text ? 'text.primary' : 'text.disabled',
          }}
          onClick={editable ? () => setDraft(text) : undefined}
        >
          {text || t('assistant_embedded_translations_empty', 'No translation')}
        </Typography>
      )}
    </Box>
  );
};
