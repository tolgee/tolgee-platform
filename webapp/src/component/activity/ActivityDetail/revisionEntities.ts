import { activityEntities } from 'tg.component/activity/activityEntities';
import {
  ActivityModel,
  EntityEnum,
  LanguageReferenceType,
} from 'tg.component/activity/types';
import { components } from 'tg.service/apiSchema.generated';

export type ModifiedEntity = components['schemas']['ModifiedEntityModel'];

type Change = { old?: unknown; new?: unknown };

type Changes = Record<string, Change | undefined>;

export const hasAllEntities = ({
  modifiedEntities,
  counts,
}: Pick<ActivityModel, 'modifiedEntities' | 'counts'>) =>
  Boolean(modifiedEntities) &&
  Object.entries(counts ?? {}).every(
    ([entityClass, count]) =>
      (modifiedEntities?.[entityClass]?.length ?? 0) >= count
  );

export const changesOnly = (entity: ModifiedEntity, shownFields: string[]) => {
  const options = activityEntities[entity.entityClass as EntityEnum];
  const changes = changesOf(entity);
  return Object.keys(options?.fields ?? {})
    .filter((field) => hasValue(changes[field]))
    .every((field) => shownFields.includes(field));
};

export const changesOf = (entity?: ModifiedEntity) =>
  (entity?.modifications ?? {}) as Changes;

export const splitForTable = (
  entities: ModifiedEntity[],
  fitsTable: (entity: ModifiedEntity) => boolean
) => {
  const inTable = entities.filter(fitsTable);
  const tableKeyIds = new Set(inTable.map((e) => e.relations?.key?.entityId));
  const isCreatedKeyInTable = (e: ModifiedEntity) =>
    e.entityClass === 'Key' &&
    tableKeyIds.has(e.entityId) &&
    Boolean(changesOf(e).name?.new) &&
    !changesOf(e).name?.old &&
    changesOnly(e, ['name', 'namespace']);
  return {
    inTable,
    createdKeyIds: entities.filter(isCreatedKeyInTable).map((e) => e.entityId),
    rest: entities.filter((e) => !fitsTable(e) && !isCreatedKeyInTable(e)),
  };
};

export const groupByClass = (entities: ModifiedEntity[]) => {
  const groups: Record<string, ModifiedEntity[]> = {};
  entities.forEach((e) => (groups[e.entityClass] ??= []).push(e));
  return groups;
};

const hasValue = (change?: Change) =>
  [change?.old, change?.new].some((value) =>
    Array.isArray(value) ? value.length > 0 : Boolean(value)
  );

export const languageOf = (entity: ModifiedEntity) =>
  entity.relations?.language?.data as unknown as
    | LanguageReferenceType
    | undefined;
