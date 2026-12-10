import { useEffect, useRef, useState } from 'react';
import {
  Box,
  CircularProgress,
  MenuItem,
  styled,
  Tooltip,
} from '@mui/material';
import { useTranslate } from '@tolgee/react';
import { HelpCircle } from '@untitled-ui/icons-react';
import { useFormikContext } from 'formik';
import { useDebounce } from 'use-debounce';

import { Select as FormSelect } from 'tg.component/common/form/fields/Select';
import { Select } from 'tg.component/common/Select';
import {
  CompactListSubheader,
  CompactMenuItem,
} from 'tg.component/ListComponents';
import { StyledInputLabel } from 'tg.component/common/TextField';
import { useProject } from 'tg.hooks/useProject';
import { components } from 'tg.service/apiSchema.generated';
import { useApiQuery } from 'tg.service/http/useQueryApi';

import {
  GitRepositoryTarget,
  gitRepositoryQuery,
} from 'tg.ee.module/developer/git/gitConnect';
import { MONOSPACE } from 'tg.ee.module/developer/git/GitFileDiff';
import {
  findGitFormat,
  findGitFormatByPath,
  GIT_FORMAT_GROUPS,
  GIT_WHOLE_FILE_FORMATS,
  GIT_FORMATS,
  isJsonPath,
} from 'tg.ee.module/developer/git/gitFormats';
import {
  GitPathField,
  StyledLabel,
} from 'tg.ee.module/developer/git/GitPathField';
import { GitPathStatus } from 'tg.ee.module/developer/git/GitPathStatus';

type PlaceModel = components['schemas']['GitTranslationFilesPlaceModel'];
type PathStatus = components['schemas']['GitPathCheckModel']['status'];

const OTHER_PATH = 'other';
const DEFAULT_FORMAT = 'generic_structured_json';
const USABLE: PathStatus[] = ['FOUND', 'NEW', 'OTHER_NAMES', 'CANNOT_LIST'];

const StyledBox = styled('div')`
  display: grid;
  gap: ${({ theme }) => theme.spacing(1.5)};
  padding: ${({ theme }) => theme.spacing(1.25, 1.75, 1.75)};
  border: 1px solid ${({ theme }) => theme.palette.divider};
  border-radius: ${({ theme }) => theme.shape.borderRadius}px;
  background: ${({ theme }) => theme.palette.emphasis[50]};
`;

const StyledLooking = styled(StyledBox)`
  display: flex;
  align-items: center;
  min-height: 62px;
  color: ${({ theme }) => theme.palette.text.secondary};
`;

const StyledFields = styled('div')`
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  align-items: start;
  gap: ${({ theme }) => theme.spacing(0, 3)};
`;

const StyledPath = styled('span')`
  font-family: ${MONOSPACE};
`;

const StyledNote = styled('span')`
  color: ${({ theme }) => theme.palette.text.secondary};
`;

const StyledOption = styled('span')`
  display: grid;
  min-width: 0;
`;

type Values = { path: string; format: string };

export type GitFilesStatus = {
  /** The path can be connected as it is now. */
  ready: boolean;
  /** The repository has no translation files at the path, so there are no keys to update. */
  noFiles: boolean;
};

const NO_FILES: PathStatus[] = ['NEW', 'OTHER_NAMES'];

type Props = {
  repository: GitRepositoryTarget;
  branch: string;
  /** False for a connection that is edited: its path is known, so nothing is looked for. */
  detect: boolean;
  onStatusChange: (status: GitFilesStatus) => void;
};

export const GitTranslationFiles = ({
  repository,
  branch,
  detect,
  onStatusChange,
}: Props) => {
  const { t } = useTranslate();
  const project = useProject();
  const { values, setFieldValue } = useFormikContext<Values>();
  const [location, setLocation] = useState<number | typeof OTHER_PATH>(
    OTHER_PATH
  );
  // The stored format of an edited connection is not replaced by a guess for the same path.
  const guessedFor = useRef(detect ? undefined : values.path);

  const filesLoadable = useApiQuery({
    url: '/v2/projects/{projectId}/git-integration/available-repositories/{repositoryId}/translation-files',
    method: 'get',
    path: { projectId: project.id, repositoryId: repository.repositoryId },
    query: { ...gitRepositoryQuery(repository), branch },
    options: { enabled: detect },
    // A repository that cannot be searched must not take over the page; the path field still works.
    fetchOptions: { disableAutoErrorHandle: true },
  });
  const files = filesLoadable.data;
  const places = files?.places ?? [];
  const looking = detect && filesLoadable.isLoading;
  // The list can come again shorter, after a new commit.
  const shownLocation =
    location !== OTHER_PATH && places[location] ? location : OTHER_PATH;

  // The stored path of a connection that is edited is not checked until it is changed.
  const storedPath = useRef(detect ? undefined : values.path);
  const unchanged = values.path === storedPath.current;

  const [typedPath] = useDebounce(values.path, 400);
  const format = GIT_FORMATS.find((f) => f.id === values.format)!;
  const checkLoadable = useApiQuery({
    url: '/v2/projects/{projectId}/git-integration/available-repositories/{repositoryId}/path-check',
    method: 'get',
    path: { projectId: project.id, repositoryId: repository.repositoryId },
    query: {
      ...gitRepositoryQuery(repository),
      branch,
      path: typedPath,
      format: format.format,
    },
    options: { enabled: !looking && !unchanged, keepPreviousData: true },
    fetchOptions: { disableAutoErrorHandle: true },
  });
  const check = unchanged ? undefined : checkLoadable.data;
  const checking =
    !unchanged &&
    !checkLoadable.isError &&
    (typedPath !== values.path || checkLoadable.isFetching || !check);
  const ready =
    unchanged ||
    (!looking &&
      (checkLoadable.isError || (!checking && USABLE.includes(check!.status))));

  function pickPlace(index: number, place: PlaceModel) {
    setLocation(index);
    setFieldValue('path', place.path);
    setFieldValue('format', formatIdOf(place) ?? DEFAULT_FORMAT);
  }

  useEffect(() => {
    if (!detect || looking) return;
    if (files?.places.length) return pickPlace(0, files.places[0]);
    setLocation(OTHER_PATH);
    setFieldValue('path', files?.defaultPath ?? '');
  }, [files, looking]);

  const jsonFormat = useRef(
    format.extension === 'json' ? values.format : DEFAULT_FORMAT
  );
  useEffect(() => {
    const byPath = findGitFormatByPath(values.path);
    if (byPath && byPath.extension !== format.extension) {
      jsonFormat.current = values.format;
      setFieldValue('format', byPath.id);
    }
    if (!byPath && isJsonPath(values.path) && format.extension !== 'json') {
      setFieldValue('format', jsonFormat.current);
    }
  }, [values.path]);

  // The last answer holds while the next one is on its way, so the option does not flicker.
  const noFiles =
    !checkLoadable.isError && !!check && NO_FILES.includes(check.status);

  useEffect(() => onStatusChange({ ready, noFiles }), [ready, noFiles]);

  useEffect(() => {
    const guessed = check?.status === 'FOUND' && formatIdOf(check);
    if (
      !guessed ||
      shownLocation !== OTHER_PATH ||
      guessedFor.current === typedPath
    )
      return;
    guessedFor.current = typedPath;
    setFieldValue('format', guessed);
  }, [check]);

  if (looking) {
    return (
      <Box display="grid">
        <StyledInputLabel>
          {t('git_connect_files', 'Translation files')}
        </StyledInputLabel>
        <StyledLooking role="status" data-cy="git-connect-files-looking">
          <CircularProgress size={16} />
          {t('git_connect_files_looking', 'Looking for translation files…')}
        </StyledLooking>
      </Box>
    );
  }

  return (
    <Box display="grid">
      <StyledInputLabel>
        {t('git_connect_files', 'Translation files')}
      </StyledInputLabel>
      <StyledBox>
        {places.length > 0 && (
          <Select
            label={t('git_connect_location', 'Location')}
            value={shownLocation}
            onChange={(e) => {
              const picked = e.target.value as number | typeof OTHER_PATH;
              if (picked === OTHER_PATH) return setLocation(OTHER_PATH);
              pickPlace(picked, places[picked]);
            }}
            renderValue={() =>
              shownLocation === OTHER_PATH ? (
                t('git_connect_location_other', 'Enter a different path')
              ) : (
                <PlaceLabel place={places[shownLocation]} />
              )
            }
            minHeight={false}
            data-cy="git-connect-location-select"
          >
            {places.map((place, index) => (
              <MenuItem
                key={place.path}
                value={index}
                data-cy="git-connect-location-item"
                data-cy-path={place.path}
              >
                <StyledOption>
                  <StyledPath>{place.path}</StyledPath>
                  <StyledNote sx={{ typography: 'caption' }}>
                    <PlaceNote place={place} />
                  </StyledNote>
                </StyledOption>
              </MenuItem>
            ))}
            <MenuItem value={OTHER_PATH} data-cy="git-connect-location-other">
              {t('git_connect_location_other', 'Enter a different path')}
            </MenuItem>
          </Select>
        )}
        {shownLocation === OTHER_PATH && (
          <StyledFields>
            <GitPathField
              repository={repository}
              branch={branch}
              suggest={files?.listed ?? !detect}
            />
            <FormSelect
              name="format"
              label={
                <StyledLabel>
                  {t('git_connect_format', 'Format')}
                  {GIT_WHOLE_FILE_FORMATS.includes(values.format) && (
                    <Tooltip
                      title={t(
                        'git_connect_format_whole_file_help',
                        'The first push can rewrite much of an existing file. Keys that are only in the repository are kept at the end.'
                      )}
                    >
                      <Box
                        component="span"
                        display="inline-flex"
                        data-cy="git-connect-format-help"
                      >
                        <HelpCircle width={15} height={15} />
                      </Box>
                    </Tooltip>
                  )}
                </StyledLabel>
              }
              minHeight={false}
              data-cy="git-connect-format-select"
              data-cy-format={values.format}
            >
              {GIT_FORMAT_GROUPS.flatMap((group) => [
                <CompactListSubheader
                  key={`group-${group.formats[0].id}`}
                  disableSticky
                  data-cy="git-connect-format-group"
                >
                  {group.name}
                </CompactListSubheader>,
                ...group.formats.map((f) => (
                  <CompactMenuItem
                    key={f.id}
                    value={f.id}
                    data-cy="git-connect-format-item"
                    data-cy-format={f.id}
                  >
                    {f.name}
                  </CompactMenuItem>
                )),
              ])}
            </FormSelect>
          </StyledFields>
        )}
        {!unchanged && (
          <GitPathStatus
            branch={branch}
            check={checkLoadable.isError ? undefined : check}
            checking={checking}
            extension={format.extension}
          />
        )}
      </StyledBox>
    </Box>
  );
};

const formatIdOf = (found: { format?: string; structureDelimiter?: string }) =>
  found.format && findGitFormat(found.format, found.structureDelimiter)?.id;

const PlaceNote = ({ place }: { place: PlaceModel }) => (
  <>
    {findGitFormat(place.format, place.structureDelimiter)?.name}
    {place.languages.length > 0 && <> · {place.languages.join(', ')}</>}
  </>
);

const PlaceLabel = ({ place }: { place: PlaceModel }) => (
  <>
    <StyledPath>{place.path}</StyledPath>
    <StyledNote>
      {' · '}
      {findGitFormat(place.format, place.structureDelimiter)?.name}
    </StyledNote>
  </>
);
