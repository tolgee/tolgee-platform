import { Box, Button, Typography } from '@mui/material';
import { Link } from 'react-router-dom';
import { useTranslate } from '@tolgee/react';

import { useApiInfiniteQuery, useApiQuery } from 'tg.service/http/useQueryApi';
import { BoxLoading } from 'tg.component/common/BoxLoading';
import {
  ShowTranslationsArguments,
  translationsLink,
} from 'tg.ee.module/assistant/translationsLink';

import { EmbeddedTranslationCell } from 'tg.ee.module/assistant/components/EmbeddedTranslationCell';

const PAGE_SIZE = 20;
const DEFAULT_COLUMNS = 3;

export const EmbeddedTranslations = ({
  args,
}: {
  args: ShowTranslationsArguments;
}) => {
  const { t } = useTranslate();
  const { projectId } = args;
  const silent = { retry: false, onError: () => undefined };
  const project = useApiQuery({
    url: '/v2/projects/{projectId}',
    method: 'get',
    path: { projectId },
    options: silent,
  });
  const query = {
    size: PAGE_SIZE,
    search: args.search,
    languages: args.languages,
    filterTag: args.filterTag,
    filterNamespace: args.filterNamespace,
  };
  const translations = useApiInfiniteQuery({
    url: '/v2/projects/{projectId}/translations',
    method: 'get',
    path: { projectId },
    query,
    options: {
      ...silent,
      getNextPageParam: (lastPage) =>
        lastPage.nextCursor && lastPage._embedded?.keys?.length === PAGE_SIZE
          ? {
              path: { projectId },
              query: { ...query, cursor: lastPage.nextCursor },
            }
          : undefined,
    },
  });

  if (project.isError || translations.isError) {
    return null;
  }
  if (!project.data || !translations.data) {
    return <BoxLoading />;
  }

  const pages = translations.data.pages;
  const keys = pages.flatMap((p) => p._embedded?.keys ?? []);
  const total = pages[0]?.page?.totalElements ?? keys.length;
  const selected = [...(pages[0]?.selectedLanguages ?? [])].sort(
    (a, b) => Number(b.base) - Number(a.base)
  );
  const languages = args.languages?.length
    ? selected
    : selected.slice(0, DEFAULT_COLUMNS);
  const permission = project.data.computedPermission;
  const canEdit = (languageId: number) =>
    permission.scopes.includes('translations.edit') &&
    (!permission.translateLanguageIds?.length ||
      permission.translateLanguageIds.includes(languageId));

  return (
    <Box data-cy="assistant-embedded-translations">
      <Box
        sx={{
          border: '1px solid',
          borderColor: 'divider',
          borderRadius: '12px',
          maxHeight: 480,
          overflowY: 'auto',
        }}
      >
        {!keys.length && (
          <Typography fontSize={14} color="text.secondary" p={1.5}>
            {t('assistant_embedded_translations_none', 'No translations match')}
          </Typography>
        )}
        {keys.map((key) => (
          <Box
            key={key.keyId}
            display="flex"
            gap={2}
            px={1.5}
            py={1}
            sx={{
              '&:not(:last-of-type)': {
                borderBottom: '1px solid',
                borderColor: 'divider',
              },
            }}
          >
            <Box flex="0 0 28%" minWidth={0}>
              <Typography fontSize={14} sx={{ wordBreak: 'break-all' }}>
                {key.keyName}
              </Typography>
              {key.keyNamespace && (
                <Typography fontSize={12} color="text.secondary">
                  {key.keyNamespace}
                </Typography>
              )}
            </Box>
            {languages.map((language) => (
              <EmbeddedTranslationCell
                key={language.tag}
                projectId={projectId}
                keyModel={key}
                language={language}
                editable={canEdit(language.id)}
              />
            ))}
          </Box>
        ))}
        {translations.hasNextPage && (
          <Box p={1} display="flex" justifyContent="center">
            <Button
              size="small"
              disabled={translations.isFetchingNextPage}
              onClick={() => translations.fetchNextPage()}
            >
              {t('assistant_embedded_translations_load_more', 'Load more')}
            </Button>
          </Box>
        )}
      </Box>
      <Box display="flex" alignItems="center" gap={1} mt={1}>
        <Typography fontSize={13} color="text.secondary" flexGrow={1}>
          {t(
            'assistant_embedded_translations_count',
            '{count, plural, one {# key} other {# keys}}',
            { count: total }
          )}
        </Typography>
        <Button
          size="small"
          component={Link}
          to={translationsLink(args)}
          data-cy="assistant-embedded-translations-open"
        >
          {t('assistant_embedded_translations_open', 'Open in translations')}
        </Button>
      </Box>
    </Box>
  );
};
