import { FunctionComponent, ReactNode } from 'react';
import { chunk } from 'lodash-es';
import { Box, styled } from '@mui/material';
import { T } from '@tolgee/react';
import { FlagImage } from '@tginternal/library/components/languages/FlagImage';
import { useProject } from 'tg.hooks/useProject';
import { useProjectPermissions } from 'tg.hooks/useProjectPermissions';
import { useBranchFromUrlPath } from 'tg.component/branching/useBranchFromUrlPath';
import { getTextDiff } from 'tg.component/activity/types/getTextDiff';
import { useApiQuery } from 'tg.service/http/useQueryApi';
import { components } from 'tg.service/apiSchema.generated';
import { buildEntity } from 'tg.component/activity/activityTools';
import { activityEntities } from 'tg.component/activity/activityEntities';
import {
  ActivityTranslationCell,
  TranslationCell,
} from 'tg.component/activity/ActivityDetail/ActivityTranslationCell';
import {
  changesOf,
  languageOf,
  ModifiedEntity,
} from 'tg.component/activity/ActivityDetail/revisionEntities';

type KeyWithTranslations = components['schemas']['KeyWithTranslationsModel'];
type Language = { tag: string; name?: string; flagEmoji?: string };

const StyledTable = styled(Box)`
  display: grid;
  margin-top: ${({ theme }) => theme.spacing(1)};
  font-size: ${({ theme }) => theme.typography.body2.fontSize};

  && > :last-child > * {
    border-bottom: none;
  }
`;

const StyledLanguage = styled(Box)`
  display: flex;
  align-items: flex-start;
  gap: ${({ theme }) => theme.spacing(1)};
  padding: ${({ theme }) => theme.spacing(1)};
  white-space: nowrap;
  color: ${({ theme }) => theme.palette.text.secondary};
  border-bottom: 1px solid ${({ theme }) => theme.palette.divider1};

  & img {
    margin-top: 2px;
  }
`;

const StyledKey = styled(Box)`
  padding: ${({ theme }) => theme.spacing(1)};
  min-width: 0;
  overflow-wrap: anywhere;
  border-bottom: 1px solid ${({ theme }) => theme.palette.divider1};
  color: ${({ theme }) => theme.palette.primary.main};
`;

const CURRENT_TEXTS_PAGE = 40;

type Props = {
  entities: ModifiedEntity[];
  createdKeyIds?: number[];
  showsSingleKey?: boolean;
  diffEnabled: boolean;
};

export const ActivityTranslationChanges: FunctionComponent<Props> = ({
  entities,
  createdKeyIds,
  showsSingleKey,
  diffEnabled,
}) => {
  const project = useProject();

  const keys = new Map(
    entities.map((e) => {
      const { entityId, data, relations } = e.relations!.key!;
      const namespace = relations?.namespace?.data?.name;
      return [entityId, { name: String(data!.name), namespace }];
    })
  );
  const keyIds = [...keys.keys()];
  const languages = getLanguages(entities, project.baseLanguage);

  const changedCells = new Map(getChangedCells(entities));
  const rowProps = { languages, changedCells, diffEnabled };

  const renderKey = (keyId: number) => {
    const { name, namespace } = keys.get(keyId)!;
    const isCreated = createdKeyIds?.includes(keyId);
    const entityAttributes = isCreated && {
      'data-cy': 'activity-detail-entity' as const,
      'data-cy-type': 'Key',
    };
    return (
      <Box {...entityAttributes}>
        {Boolean(namespace) && (
          <Box color="text.secondary">{String(namespace)}</Box>
        )}
        {isCreated ? (
          <span
            data-cy="activity-detail-field"
            data-cy-type="Key"
            data-cy-field="name"
          >
            {diffEnabled ? getTextDiff({ new: name }) : name}
          </span>
        ) : (
          name
        )}
      </Box>
    );
  };

  if (keyIds.length === 1) {
    return (
      <StyledTable
        data-cy="activity-translation-changes"
        sx={{ gridTemplateColumns: 'minmax(140px, auto) 1fr' }}
      >
        {showsSingleKey && (
          <StyledKey gridColumn="1 / -1">{renderKey(keyIds[0])}</StyledKey>
        )}
        <KeyRows
          {...rowProps}
          keyIds={keyIds}
          renderRow={(_, cells) =>
            languages.map((language, i) => (
              <Box key={language.tag} display="contents">
                <LanguageLabel language={language} />
                {cells[i]}
              </Box>
            ))
          }
        />
      </StyledTable>
    );
  }

  return (
    <StyledTable
      data-cy="activity-translation-changes"
      sx={{
        overflowX: 'auto',
        gridTemplateColumns: `minmax(120px, 0.8fr) repeat(${languages.length}, minmax(140px, 1.5fr))`,
      }}
    >
      <StyledLanguage>
        <T keyName="activity_revision_key" />
      </StyledLanguage>
      {languages.map((language) => (
        <LanguageLabel key={language.tag} language={language} />
      ))}
      {chunk(keyIds, CURRENT_TEXTS_PAGE).map((pageKeyIds) => (
        <KeyRows
          key={pageKeyIds[0]}
          {...rowProps}
          keyIds={pageKeyIds}
          renderRow={(keyId, cells) => (
            <Box
              key={keyId}
              display="contents"
              data-cy="activity-translation-changes-key"
            >
              <StyledKey>{renderKey(keyId)}</StyledKey>
              {cells}
            </Box>
          )}
        />
      ))}
    </StyledTable>
  );
};

type KeyRowsProps = {
  keyIds: number[];
  languages: Language[];
  changedCells: Map<string, TranslationCell>;
  diffEnabled: boolean;
  renderRow: (keyId: number, cells: ReactNode[]) => ReactNode;
};

const KeyRows = ({
  keyIds,
  languages,
  changedCells,
  diffEnabled,
  renderRow,
}: KeyRowsProps) => {
  const project = useProject();
  const branch = useBranchFromUrlPath();
  const { satisfiesPermission } = useProjectPermissions();
  const current = useApiQuery({
    url: '/v2/projects/{projectId}/translations',
    method: 'get',
    path: { projectId: project.id },
    query: {
      filterKeyId: keyIds,
      languages: languages.map((l) => l.tag),
      size: keyIds.length,
      branch,
    },
    options: {
      enabled: satisfiesPermission('translations.view'),
      keepPreviousData: true,
    },
  });
  const currentCells = new Map(
    getCurrentCells(current.data?._embedded?.keys ?? [])
  );

  return (
    <>
      {keyIds.map((keyId) =>
        renderRow(
          keyId,
          languages.map(({ tag }) => {
            const id = cellId(keyId, tag);
            return (
              <ActivityTranslationCell
                key={tag}
                cell={changedCells.get(id) ?? currentCells.get(id)}
                languageTag={tag}
                diffEnabled={diffEnabled}
              />
            );
          })
        )
      )}
    </>
  );
};

export const fitsTranslationTable = (entities: ModifiedEntity[]) =>
  entities.length > 0 &&
  entities.every(
    (e) =>
      e.entityClass === 'Translation' &&
      e.relations?.key?.data &&
      e.relations?.language?.data &&
      getChangedFields(e).length > 0
  );

const LanguageLabel = ({ language }: { language: Language }) => (
  <StyledLanguage>
    {language.flagEmoji && (
      <FlagImage flagEmoji={language.flagEmoji} height={16} />
    )}
    {language.name ?? language.tag}
  </StyledLanguage>
);

const getLanguages = (entities: ModifiedEntity[], base?: Language) => {
  const languages = new Map<string, Language>();
  if (base) languages.set(base.tag, base);
  entities.map((e) => languageOf(e)!).forEach((l) => languages.set(l.tag, l));
  return [...languages.values()];
};

const getCurrentCells = (
  keys: KeyWithTranslations[]
): [string, TranslationCell][] =>
  keys.flatMap((key) =>
    Object.entries(key.translations).map(
      ([tag, translation]): [string, TranslationCell] => [
        cellId(key.keyId, tag),
        {
          changes: [],
          state: translation.state,
          text: translation.text,
          isCurrent: true,
        },
      ]
    )
  );

const getChangedCells = (
  entities: ModifiedEntity[]
): [string, TranslationCell][] =>
  entities.map((entity) => [
    cellId(entity.relations!.key!.entityId, languageOf(entity)!.tag),
    {
      changes: getChangedFields(entity),
      state: changesOf(entity).state?.new as string | undefined,
      text: entity.description?.text as unknown as string | undefined,
    },
  ]);

const getChangedFields = (entity: ModifiedEntity) =>
  buildEntity(
    'Translation',
    entity,
    activityEntities.Translation,
    Object.keys(activityEntities.Translation.fields)
  ).fields;

const cellId = (keyId: number, languageTag: string) =>
  `${keyId}:${languageTag}`;
