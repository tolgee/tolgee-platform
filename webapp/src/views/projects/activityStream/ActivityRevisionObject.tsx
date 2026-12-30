import { Box, styled, Tooltip } from '@mui/material';
import { T } from '@tolgee/react';
import { FlagImage } from '@tginternal/library/components/languages/FlagImage';
import { useListFormatter } from 'tg.hooks/useLocale';
import { RevisionObject } from 'tg.views/projects/activityStream/revisionObject';

const StyledObject = styled(Box)`
  flex-basis: 100%;
  display: flex;
  align-items: center;
  gap: 5px;
  color: ${({ theme }) => theme.palette.primary.main};
`;

const StyledFlags = styled('span')`
  display: inline-flex;
  gap: 5px;

  &.muted {
    filter: grayscale(1);
    opacity: 0.45;
  }
`;

export const ActivityRevisionObject = ({
  object,
}: {
  object: RevisionObject;
}) => (
  <StyledObject data-cy="activity-revision-object">
    <ObjectContent object={object} />
  </StyledObject>
);

const ObjectContent = ({ object }: { object: RevisionObject }) => {
  const formatList = useListFormatter();
  switch (object.type) {
    case 'outdated':
      return <OutdatedObject {...object} />;
    case 'name':
      return <>{object.name}</>;
    case 'keys':
      return object.moreCount > 0 ? (
        <T
          keyName="activity_object_keys_more"
          params={{ keys: object.names.join(', '), count: object.moreCount }}
        />
      ) : (
        <>{formatList(object.names)}</>
      );
    case 'keyCount':
      return (
        <T
          keyName="activity_object_key_count"
          params={{ count: object.count }}
        />
      );
    case 'translationCount':
      return (
        <T
          keyName="activity_object_translation_count"
          params={{ count: object.count }}
        />
      );
  }
};

const OutdatedObject = ({
  keyName,
  changed,
  outdated,
}: Extract<RevisionObject, { type: 'outdated' }>) => {
  const formatList = useListFormatter();
  return (
    <>
      <span>{keyName}</span>
      {changed.map((lang) => (
        <Tooltip key={lang.tag} title={lang.name} disableInteractive>
          <StyledFlags>
            <FlagImage flagEmoji={lang.flagEmoji} height={14} />
          </StyledFlags>
        </Tooltip>
      ))}
      <Tooltip
        title={
          <T
            keyName="activity_flags_outdated"
            params={{ languages: formatList(outdated.map((l) => l.name)) }}
          />
        }
        disableInteractive
      >
        <StyledFlags className="muted">
          {outdated.map((lang) => (
            <FlagImage key={lang.tag} flagEmoji={lang.flagEmoji} height={14} />
          ))}
        </StyledFlags>
      </Tooltip>
    </>
  );
};
