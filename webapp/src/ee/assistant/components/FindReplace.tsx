import { useState } from 'react';
import { Box, Button, Checkbox, Pagination, Typography } from '@mui/material';
import { T, useTranslate } from '@tolgee/react';

import { useApiMutation, useApiQuery } from 'tg.service/http/useQueryApi';
import { apiSchemaHttpService } from 'tg.service/http/ApiSchemaHttpService';
import { BoxLoading } from 'tg.component/common/BoxLoading';
import { LanguageValue } from 'tg.component/languages/LanguageValue';
import {
  excludedKeyIds,
  FindReplaceArguments,
  isKeySelected,
  KeySelection,
  selectAllKeys,
  selectedKeyCount,
  selectNoKeys,
  toggleKey,
} from 'tg.ee.module/assistant/findReplace';

import { FindReplaceRow } from 'tg.ee.module/assistant/components/FindReplaceRow';

const PAGE_SIZE = 20;
const ID_PAGE_SIZE = 100;
const MAX_EXCLUDED = 1000;

const Code = ({ children }: { children: string }) => (
  <Box
    component="code"
    sx={{
      px: 0.5,
      borderRadius: 1,
      bgcolor: 'action.hover',
      fontSize: 13,
      wordBreak: 'break-word',
    }}
  >
    {children}
  </Box>
);

type Props = {
  args: FindReplaceArguments;
  /** The call finished in this session; a card restored from history may already have been applied. */
  live: boolean;
};

export const FindReplace = ({ args, live }: Props) => {
  const { t } = useTranslate();
  const { projectId, languageTag, find, replace, caseSensitive } = args;
  const [page, setPage] = useState(1);
  const [selection, setSelection] = useState<KeySelection>(
    live ? selectAllKeys : selectNoKeys
  );
  const [replaced, setReplaced] = useState<{
    count: number;
    expected: number;
  }>();
  const [collecting, setCollecting] = useState(false);

  const silent = { retry: false, onError: () => undefined };
  const project = useApiQuery({
    url: '/v2/projects/{projectId}',
    method: 'get',
    path: { projectId },
    options: silent,
  });
  const languages = useApiQuery({
    url: '/v2/projects/{projectId}/languages',
    method: 'get',
    path: { projectId },
    query: { size: 1000 },
    options: silent,
  });
  const query = { languageTag, find, caseSensitive };
  const matches = useApiQuery({
    url: '/v2/projects/{projectId}/assistant/find-replace/matches',
    method: 'get',
    path: { projectId },
    query: { ...query, page: page - 1, size: PAGE_SIZE },
    options: { ...silent, keepPreviousData: true },
  });
  const apply = useApiMutation({
    url: '/v2/projects/{projectId}/assistant/find-replace/apply',
    method: 'post',
    invalidatePrefix: '/v2/projects/{projectId}',
  });

  if (project.isError || languages.isError || matches.isError) {
    return null;
  }
  if (!project.data || !languages.data || !matches.data) {
    return <BoxLoading />;
  }

  const language = languages.data._embedded?.languages?.find(
    (l) => l.tag === languageTag
  );
  if (!language) {
    return null;
  }
  const permission = project.data.computedPermission;
  const canEdit =
    permission.scopes.includes('translations.edit') &&
    (!permission.translateLanguageIds?.length ||
      permission.translateLanguageIds.includes(language.id));
  const canApply = canEdit && live;

  const { total } = matches.data;
  const rows = matches.data.matches;
  const selectedCount = selectedKeyCount(selection, total);
  const excludedCount = total - selectedCount;
  const running = apply.isLoading || collecting;

  const matchKeyIds = async (page: number) => {
    const result = await apiSchemaHttpService.schemaRequest(
      '/v2/projects/{projectId}/assistant/find-replace/matches',
      'get'
    )({
      path: { projectId },
      query: { ...query, page, size: ID_PAGE_SIZE },
    });
    return result.matches.map((m) => m.keyId);
  };

  const submit = async () => {
    setCollecting(true);
    const expected = selectedCount;
    const excluded = await excludedKeyIds(
      selection,
      total,
      ID_PAGE_SIZE,
      matchKeyIds
    ).finally(() => setCollecting(false));
    apply.mutate(
      {
        path: { projectId },
        content: {
          'application/json': {
            languageTag,
            find,
            replace,
            caseSensitive,
            excludedKeyIds: excluded,
          },
        },
      },
      {
        onSuccess: (result) => {
          setReplaced({ count: result.replacedCount, expected });
          setPage(1);
          setSelection(selectNoKeys());
        },
      }
    );
  };

  return (
    <Box data-cy="assistant-find-replace">
      <Typography fontSize={14} mb={1} component="div">
        <T
          keyName="assistant_find_replace_title"
          defaultValue="Replace {find} with {replace} in {language}"
          params={{
            find: <Code>{find}</Code>,
            replace: <Code>{replace}</Code>,
            language: (
              <Box component="span" display="inline-flex">
                <LanguageValue language={language} />
              </Box>
            ),
          }}
        />
      </Typography>
      {!canEdit && (
        <Typography fontSize={13} color="text.secondary" mb={1}>
          {t(
            'assistant_find_replace_read_only',
            'You cannot edit translations in this language.'
          )}
        </Typography>
      )}
      {canEdit && !live && (
        <Typography
          fontSize={13}
          color="text.secondary"
          mb={1}
          data-cy="assistant-find-replace-restored"
        >
          {t(
            'assistant_find_replace_restored',
            'This replacement is from an earlier session. Ask again to run it.'
          )}
        </Typography>
      )}
      <Box
        sx={{
          border: '1px solid',
          borderColor: 'divider',
          borderRadius: '12px',
        }}
      >
        {!total && (
          <Typography fontSize={14} color="text.secondary" p={1.5}>
            {t(
              'assistant_find_replace_none',
              'No translations contain "{find}"',
              {
                find,
              }
            )}
          </Typography>
        )}
        {total > 0 && canApply && (
          <Box
            display="flex"
            alignItems="center"
            px={0.5}
            sx={{ borderBottom: '1px solid', borderColor: 'divider' }}
          >
            <Checkbox
              size="small"
              data-cy="assistant-find-replace-select-all"
              checked={selectedCount === total}
              indeterminate={selectedCount > 0 && selectedCount < total}
              onChange={() =>
                setSelection(
                  selectedCount < total ? selectAllKeys() : selectNoKeys()
                )
              }
            />
            <Typography fontSize={13} color="text.secondary">
              {t(
                'assistant_find_replace_selected',
                '{selected} of {total, plural, one {# selected} other {# selected}}',
                { selected: selectedCount, total }
              )}
            </Typography>
          </Box>
        )}
        {rows.map((row) => (
          <FindReplaceRow
            key={row.keyId}
            row={row}
            find={find}
            replace={replace}
            caseSensitive={caseSensitive}
            canEdit={canApply}
            selected={isKeySelected(selection, row.keyId)}
            onToggle={() => setSelection(toggleKey(selection, row.keyId))}
          />
        ))}
      </Box>
      {total > PAGE_SIZE && (
        <Box display="flex" justifyContent="center" mt={1}>
          <Pagination
            size="small"
            page={page}
            count={Math.ceil(total / PAGE_SIZE)}
            onChange={(_, value) => setPage(value)}
          />
        </Box>
      )}
      {replaced !== undefined && (
        <Typography fontSize={13} color="success.main" mt={1}>
          {t(
            'assistant_find_replace_done',
            'Replaced in {count, plural, one {# translation} other {# translations}}',
            { count: replaced.count }
          )}
        </Typography>
      )}
      {replaced !== undefined && replaced.count !== replaced.expected && (
        <Typography
          fontSize={13}
          color="warning.main"
          data-cy="assistant-find-replace-count-changed"
        >
          {t(
            'assistant_find_replace_count_changed',
            '{expected, plural, one {# translation was} other {# translations were}} selected: the matches changed after they were shown.',
            { expected: replaced.expected }
          )}
        </Typography>
      )}
      {canApply &&
        total > 0 &&
        (replaced === undefined || selectedCount > 0) && (
          <Box display="flex" alignItems="center" gap={1} mt={1}>
            <Button
              variant="contained"
              color="primary"
              size="small"
              data-cy="assistant-find-replace-apply"
              disabled={
                !selectedCount || running || excludedCount > MAX_EXCLUDED
              }
              onClick={submit}
            >
              {t(
                'assistant_find_replace_apply',
                'Replace in {count, plural, one {# translation} other {# translations}}',
                { count: selectedCount }
              )}
            </Button>
            {excludedCount > MAX_EXCLUDED && (
              <Typography fontSize={13} color="text.secondary">
                {t(
                  'assistant_find_replace_too_many_excluded',
                  'Too many keys deselected. Narrow the search instead.'
                )}
              </Typography>
            )}
          </Box>
        )}
    </Box>
  );
};
