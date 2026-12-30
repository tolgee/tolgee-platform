import { FunctionComponent } from 'react';
import { Box, styled } from '@mui/material';
import { T } from '@tolgee/react';
import { getLanguageDirection } from 'tg.fixtures/getLanguageDirection';
import { useProject } from 'tg.hooks/useProject';
import { Tag } from 'tg.views/projects/translations/Tags/Tag';
import {
  changesOf,
  changesOnly,
  languageOf,
  ModifiedEntity,
} from 'tg.component/activity/ActivityDetail/revisionEntities';

type Entities = Record<string, ModifiedEntity[]>;

const StyledTable = styled(Box)`
  display: grid;
  margin-top: ${({ theme }) => theme.spacing(1)};
  font-size: ${({ theme }) => theme.typography.body2.fontSize};

  && > :last-child > * {
    border-bottom: none;
  }

  & > .head,
  & > .row > * {
    padding: ${({ theme }) => theme.spacing(1)};
    min-width: 0;
    overflow-wrap: anywhere;
    border-bottom: 1px solid ${({ theme }) => theme.palette.divider1};
  }
`;

const StyledHead = styled(Box)`
  font-weight: 500;
`;

const StyledKey = styled(Box)`
  color: ${({ theme }) => theme.palette.primary.main};
`;

const StyledTags = styled(Box)`
  display: flex;
  flex-wrap: wrap;
  gap: ${({ theme }) => theme.spacing(0.5)};
`;

const StyledNone = styled('span')`
  color: ${({ theme }) => theme.palette.text.disabled};
  font-style: italic;
`;

const None = () => (
  <StyledNone>
    <T keyName="activity_value_none" />
  </StyledNone>
);

export const ActivityKeyCreatedChanges: FunctionComponent<{
  entities: Entities;
}> = ({ entities }) => {
  const project = useProject();
  const baseTag = project.baseLanguage?.tag;

  const keys = getCreatedKeys(entities, baseTag);

  return (
    <StyledTable
      data-cy="activity-key-created-changes"
      sx={{
        gridTemplateColumns: [
          keys.length > 1 && 'minmax(120px, 1fr)',
          keys.some((k) => k.description) ? 'minmax(100px, 1fr)' : 'auto',
          'minmax(140px, 1.6fr)',
          'minmax(90px, auto)',
          'minmax(90px, auto)',
        ]
          .filter(Boolean)
          .join(' '),
      }}
    >
      {keys.length > 1 && (
        <StyledHead className="head">
          <T keyName="activity_revision_key" />
        </StyledHead>
      )}
      <StyledHead className="head">
        <T keyName="activity_revision_description" />
      </StyledHead>
      <StyledHead className="head">
        <T keyName="activity_revision_base_language" />
      </StyledHead>
      <StyledHead className="head">
        <T keyName="activity_revision_namespace" />
      </StyledHead>
      <StyledHead className="head">
        <T keyName="activity_revision_tags" />
      </StyledHead>
      {keys.map((key) => (
        <Box key={key.id} display="contents" className="row">
          {keys.length > 1 && <StyledKey>{key.name}</StyledKey>}
          <Box>{key.description || <None />}</Box>
          <Box dir={getLanguageDirection(baseTag)}>
            {key.baseText || <None />}
          </Box>
          <Box>{key.namespace || <None />}</Box>
          <StyledTags>
            {key.tags.length ? (
              key.tags.map((tag) => <Tag key={tag} name={tag} />)
            ) : (
              <None />
            )}
          </StyledTags>
        </Box>
      ))}
    </StyledTable>
  );
};

export const fitsKeyCreatedTable = (entities: Entities, baseTag?: string) =>
  Boolean(entities.Key?.length) &&
  Object.values(entities)
    .flat()
    .every((entity) => fitsColumns(entity, baseTag));

const fitsColumns = (entity: ModifiedEntity, baseTag?: string) => {
  switch (entity.entityClass) {
    case 'Key':
      return changesOnly(entity, ['name', 'namespace']);
    case 'KeyMeta':
      return changesOnly(entity, ['description', 'tags']);
    case 'Translation':
      return (
        languageOf(entity)?.tag === baseTag &&
        changesOnly(entity, ['text', 'state'])
      );
    case 'Namespace':
      return true;
  }
  return false;
};

const getCreatedKeys = (entities: Entities, baseTag?: string) =>
  (entities.Key ?? []).map((key) => {
    const keyMods = changesOf(key);
    const meta = (entities.KeyMeta ?? []).find(
      (m) => m.relations?.key?.entityId === key.entityId
    );
    const base = (entities.Translation ?? []).find(
      (t) =>
        t.relations?.key?.entityId === key.entityId &&
        languageOf(t)?.tag === baseTag
    );
    const tags = changesOf(meta).tags?.new;
    return {
      id: key.entityId,
      name: nameOf(keyMods.name?.new) ?? '',
      description: changesOf(meta).description?.new as string | undefined,
      baseText: changesOf(base).text?.new as string | undefined,
      namespace:
        nameOf(keyMods.namespace?.new) ??
        nameOf(key.relations?.namespace?.data),
      tags: Array.isArray(tags) ? (tags as string[]) : [],
    };
  });

const nameOf = (value: unknown) => {
  if (!value) return undefined;
  if (typeof value === 'object') {
    const v = value as { name?: unknown; data?: { name?: unknown } };
    return (v.data?.name ?? v.name) as string | undefined;
  }
  return String(value);
};
