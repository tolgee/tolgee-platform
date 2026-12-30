import {
  LanguageReferenceType,
  ProjectActivityModel,
} from 'tg.component/activity/types';
import {
  changesOf,
  languageOf,
  ModifiedEntity,
} from 'tg.component/activity/ActivityDetail/revisionEntities';

export type RevisionObject =
  | {
      type: 'outdated';
      keyName: string;
      changed: LanguageReferenceType[];
      outdated: LanguageReferenceType[];
    }
  | { type: 'name'; name: string }
  | { type: 'keys'; names: string[]; moreCount: number }
  | { type: 'keyCount'; count: number }
  | { type: 'translationCount'; count: number };

const SHOWN_KEY_NAMES = 2;

const TYPES_WITH_OWN_OBJECT: string[] = [
  'KEY_SOFT_DELETE',
  'KEY_HARD_DELETE',
  'BATCH_KEY_HARD_DELETE',
  'KEY_RESTORE',
  'BATCH_KEY_RESTORE',
  'BATCH_TAG_KEYS',
  'BATCH_UNTAG_KEYS',
  'COMPLEX_TAG_OPERATION',
  'BATCH_SET_KEYS_NAMESPACE',
];

export const getRevisionObject = (
  data: ProjectActivityModel,
  hasReferences: boolean
): RevisionObject | undefined => {
  const outdated = getOutdatedObject(data);
  if (outdated) return outdated;
  if (hasReferences && !TYPES_WITH_OWN_OBJECT.includes(data.type)) {
    return undefined;
  }
  const name = getNamespaceRename(data) ?? getTaskName(data);
  if (name) return { type: 'name', name };
  return getKeysObject(data) ?? getOtherObject(data);
};

const getOutdatedObject = (
  data: ProjectActivityModel
): RevisionObject | undefined => {
  if (data.type !== 'SET_TRANSLATIONS') return undefined;
  const translations = data.modifiedEntities?.Translation ?? [];
  const languagesOf = (entities: ModifiedEntity[]) =>
    entities.map(languageOf).filter(isPresent);
  const outdated = translations.filter(isOnlyOutdated);
  if (!outdated.length) return undefined;
  return {
    type: 'outdated',
    keyName: String(outdated[0].relations?.key?.data?.name ?? ''),
    changed: languagesOf(translations.filter((e) => !isOnlyOutdated(e))),
    outdated: languagesOf(outdated),
  };
};

const isOnlyOutdated = (entity: ModifiedEntity) => {
  const changes = changesOf(entity);
  return changes.outdated?.new === true && !changes.text;
};

const getNamespaceRename = ({ modifiedEntities }: ProjectActivityModel) => {
  const namespace = modifiedEntities?.Namespace?.[0];
  const name = namespace && changesOf(namespace).name;
  if (!name?.old || !name.new || modifiedEntities?.Key) return undefined;
  return `${name.old} → ${name.new}`;
};

const getTaskName = ({ modifiedEntities }: ProjectActivityModel) => {
  const task = modifiedEntities?.Task?.[0];
  const relatedTask = modifiedEntities?.TaskKey?.[0]?.relations?.task;
  const name =
    changesOf(task).name?.new ??
    task?.description?.name ??
    relatedTask?.data?.name;
  return name ? String(name) : undefined;
};

const getKeysObject = (
  data: ProjectActivityModel
): RevisionObject | undefined => {
  const names = getKeyNames(data);
  const count = Math.max(
    names.length,
    Number(
      data.params?.KeyCount ?? data.counts?.Key ?? data.counts?.KeyMeta ?? 0
    )
  );
  if (names.length) {
    const shownNames = names.slice(0, SHOWN_KEY_NAMES);
    return {
      type: 'keys',
      names: shownNames,
      moreCount: count - shownNames.length,
    };
  }
  return count ? { type: 'keyCount', count } : undefined;
};

const getKeyNames = (data: ProjectActivityModel) => {
  const entities = getEntities(data).filter(
    (e) => data.type !== 'IMPORT' || !isRemoved(e)
  );
  const keys = entities
    .filter((e) => e.entityClass === 'Key')
    .map((e): KeyName => [e.entityId, getName(e)]);
  const relatedKeys = entities.flatMap((e) => getRelatedKeyNames(e.relations));
  const namedKeys = [...keys, ...relatedKeys].filter(([, name]) => name);
  return [...new Map(namedKeys).values()].filter(isPresent);
};

const getOtherObject = (
  data: ProjectActivityModel
): RevisionObject | undefined => {
  const name = getEntities(data).map(getName).find(isPresent);
  if (name) return { type: 'name', name };
  const count = Number(
    data.params?.TranslationCount ?? data.counts?.Translation ?? 0
  );
  return count ? { type: 'translationCount', count } : undefined;
};

const getEntities = (data: ProjectActivityModel) =>
  Object.values(data.modifiedEntities ?? {}).flat();

const isRemoved = (entity: ModifiedEntity) => {
  const changes = Object.values(changesOf(entity));
  return changes.some((c) => c?.old) && changes.every((c) => !c?.new);
};

const getName = (entity: ModifiedEntity) => {
  const change = changesOf(entity).name;
  const name = entity.description?.name ?? change?.new ?? change?.old;
  return name ? String(name) : undefined;
};

type KeyName = [id: number, name: string | undefined];

type Relations = Record<
  string,
  { entityId: number; data?: Record<string, unknown>; relations?: Relations }
>;

const getRelatedKeyNames = (
  relations?: ModifiedEntity['relations'] | Relations
): KeyName[] =>
  Object.entries((relations ?? {}) as Relations).flatMap(([name, relation]) => [
    ...(name === 'key' && relation.data?.name
      ? [[relation.entityId, String(relation.data.name)] as KeyName]
      : []),
    ...getRelatedKeyNames(relation.relations),
  ]);

const isPresent = <T>(value: T | undefined): value is T => value !== undefined;
