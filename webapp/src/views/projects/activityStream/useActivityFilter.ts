import { useState } from 'react';
import { useTranslate } from '@tolgee/react';
import { useProject } from 'tg.hooks/useProject';
import { useUser } from 'tg.globalContext/helpers';
import { useProjectPermissions } from 'tg.hooks/useProjectPermissions';
import { useApiQuery } from 'tg.service/http/useQueryApi';
import { ActionType } from 'tg.component/activity/types';
import { MENTION_FILTER } from 'tg.views/projects/activityStream/activityCategories';
import { getVisibleActions } from 'tg.views/projects/activityStream/visibleActions';
import { useActivityPeople } from 'tg.views/projects/activityStream/useActivityPeople';
import { useActivityTree } from 'tg.views/projects/activityStream/useActivityTree';
import {
  FilterPreset,
  ListFilter,
  TreeFilter,
} from 'tg.views/projects/activityStream/ActivityFilterOptions';
import {
  decodeSelection,
  EncodedSelection,
  encodeExclusion,
  encodeSelection,
  isNone,
  NOTHING,
  parseSelection,
  sameSet,
} from 'tg.fixtures/urlSelection';

export type ActivityFilter = {
  users: EncodedSelection;
  activities: EncodedSelection;
  languages: EncodedSelection;
};

export const DEFAULT_ACTIVITY_FILTER: ActivityFilter = {
  users: [],
  activities: [],
  languages: [],
};

export const useActivityFilter = (
  urlFilter: ActivityFilter,
  setFilter: (filter: ActivityFilter) => void,
  { enabled }: { enabled: boolean }
) => {
  const { t } = useTranslate();
  const project = useProject();
  const user = useUser();
  const { satisfiesPermission } = useProjectPermissions();
  const canViewMembers = satisfiesPermission('members.view');
  const filter = canViewMembers ? urlFilter : { ...urlFilter, users: [] };

  const path = { projectId: project.id };
  const members = useApiQuery({
    url: '/v2/projects/{projectId}/users',
    method: 'get',
    path,
    query: { size: 1000 },
    options: { enabled: enabled && canViewMembers },
  });
  const languages = useApiQuery({
    url: '/v2/projects/{projectId}/languages',
    method: 'get',
    path,
    query: { size: 1000 },
    options: { enabled },
  });
  const bounds = useApiQuery({
    url: '/v2/projects/{projectId}/activity/stream/bounds',
    method: 'get',
    path,
    options: { enabled },
  });

  const memberList = members.data?._embedded?.users ?? [];
  const languageList = languages.data?._embedded?.languages ?? [];
  const visibleActions = getVisibleActions(
    bounds.isError ? undefined : bounds.data?.presentTypes ?? []
  );

  const allUsers = memberList.map((m) => String(m.id));
  const allTypes = visibleActions.flatMap((a) => a.types);
  const allTags = languageList.map((l) => l.tag);
  const selectedUsers = decodeSelection(filter.users, allUsers);
  const selectedTypes = decodeSelection(filter.activities, allTypes);

  const { query, selectsNothing } = toStreamQuery(
    filter,
    selectedTypes,
    languageList
  );
  const filtersLanguages = filter.languages.length > 0;
  const isLoading =
    (filtersLanguages && languages.isLoading) ||
    (filter.activities.length > 0 && bounds.isLoading);
  const languagesFailed =
    filtersLanguages && languages.isError && !languages.data;
  const nothingSelected = !isLoading && !languagesFailed && selectsNothing;

  const createPreset = (
    field: keyof ActivityFilter,
    preset: { id: string; label: string; param: EncodedSelection }
  ): FilterPreset => {
    const checked = sameSet(preset.param, filter[field]);
    return {
      ...preset,
      checked,
      indeterminate: !checked && !preset.param.length && !isNone(filter[field]),
      onToggle: () =>
        setFilter({ ...filter, [field]: checked ? NOTHING : preset.param }),
    };
  };

  const createOnChange =
    (field: keyof ActivityFilter, all: string[]) => (selected: string[]) =>
      setFilter({
        ...filter,
        [field]: encodeSelection(selected, all, filter[field]),
      });

  const userPresets = [
    createPreset('users', {
      id: 'ALL',
      label: t('activity_stream_all_users'),
      param: [],
    }),
    createPreset('users', {
      id: 'EXCEPT_ME',
      label: t('activity_stream_except_me'),
      param: encodeExclusion([String(user?.id)]),
    }),
  ];
  const people = useActivityPeople(memberList, selectedUsers, {
    nobody: isNone(filter.users),
    isLoading: members.isLoading,
    hasUnknown: parseSelection(filter.users).included.some(
      (id) => !allUsers.includes(id)
    ),
  });
  const users: ListFilter = {
    value: selectedUsers,
    onChange: createOnChange('users', allUsers),
    presets: userPresets,
    options: people.options,
    summary: userPresets.find((p) => p.checked)?.label ?? people.summary,
  };

  const tree = useActivityTree(visibleActions, selectedTypes);
  const [expanded, setExpanded] = useState<string[]>([]);
  const activities: TreeFilter = {
    ...tree,
    summary: bounds.isLoading ? '' : tree.summary,
    value: selectedTypes,
    onChange: createOnChange('activities', allTypes),
    presets: [
      createPreset('activities', {
        id: 'ALL',
        label: t('activity_stream_all_activities'),
        param: [],
      }),
    ],
    expanded,
    onToggleExpanded: (group) =>
      setExpanded((e) =>
        e.includes(group) ? e.filter((g) => g !== group) : [...e, group]
      ),
  };

  return {
    query,
    isLoading,
    nothingSelected,
    canLoad: !isLoading && !languagesFailed && !nothingSelected,
    languagesFailed,
    retryLanguages: () => languages.refetch(),
    isActive: Object.values(filter).some((param) => param.length > 0),
    since: bounds.data?.since,
    users: canViewMembers ? users : undefined,
    activities,
    languages: {
      languages: languageList,
      value: decodeSelection(filter.languages, allTags),
      onChange: createOnChange('languages', allTags),
    },
  };
};

const toStreamQuery = (
  filter: ActivityFilter,
  selectedTypes: string[],
  languageList: { id: number; tag: string }[]
) => {
  const people = parseSelection(filter.users);
  const tags = parseSelection(filter.languages);
  const filtersActivities = filter.activities.length > 0;
  const toLanguageIds = (selected: string[]) =>
    languageList.filter((l) => selected.includes(l.tag)).map((l) => l.id);
  const languageIds = toLanguageIds(tags.included);

  return {
    query: {
      filterAuthor: toIds(people.included),
      filterNotAuthor: toIds(people.excluded),
      filterType: filtersActivities
        ? (selectedTypes.filter(
            (type) => type !== MENTION_FILTER
          ) as ActionType[])
        : undefined,
      filterMentions:
        filtersActivities && selectedTypes.includes(MENTION_FILTER)
          ? true
          : undefined,
      filterLanguage: languageIds.length ? languageIds : undefined,
      filterNotLanguage: tags.excluded.length
        ? toLanguageIds(tags.excluded)
        : undefined,
    },
    selectsNothing:
      isNone(filter.users) ||
      isNone(filter.languages) ||
      (tags.included.length > 0 && !languageIds.length) ||
      (filtersActivities && !selectedTypes.length),
  };
};

const toIds = (values: string[]) => {
  const ids = values.map(Number).filter(Number.isInteger);
  return ids.length ? ids : undefined;
};
