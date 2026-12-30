import { FunctionComponent } from 'react';
import { Box, styled } from '@mui/material';
import { T } from '@tolgee/react';
import { useProject } from 'tg.hooks/useProject';
import { useServiceName } from 'tg.hooks/useServiceName';
import { buildActivity } from 'tg.component/activity/activityTools';
import { AnyReference } from 'tg.component/activity/references/AnyReference';
import { ActivityTitle } from 'tg.component/activity/ActivityTitle';
import {
  ActivityModel,
  ProjectActivityModel,
} from 'tg.component/activity/types';
import { ActorAvatar, ActorName } from 'tg.component/activity/SystemActor';
import { ActivityRowShell } from 'tg.views/projects/activityStream/ActivityRowShell';
import { ActivityRevisionPreview } from 'tg.views/projects/activityStream/ActivityRevisionPreview';
import { ActivityRevisionObject } from 'tg.views/projects/activityStream/ActivityRevisionObject';
import { getActivityPhrase } from 'tg.views/projects/activityStream/activityPhrase';
import { getRevisionObject } from 'tg.views/projects/activityStream/revisionObject';

const StyledSecondLine = styled(Box)`
  flex-basis: 100%;
  min-width: 0;
`;

type Props = {
  data: ProjectActivityModel;
  onClick: () => void;
} & ({ expanded: boolean } | { opensDialog: true });

export const ActivityRevisionRow: FunctionComponent<Props> = ({
  data,
  ...behavior
}) => {
  const project = useProject();
  const getServiceName = useServiceName();

  const actor = <Actor data={data} />;
  const activity = buildActivity(data as ActivityModel, true);
  const { titleReferences } = activity.options ?? {};
  const phrase = getActivityPhrase(data, {
    actor,
    baseTag: project.baseLanguage?.tag,
    getServiceName,
  });
  const references = activity.references.filter(
    ({ type }) => !titleReferences || titleReferences.includes(type)
  );
  const object = getRevisionObject(data, references.length > 0);

  return (
    <ActivityRowShell
      data-cy="activity-revision-row"
      data-cy-type={data.type}
      avatar={
        <ActorAvatar
          systemActor={data.systemActor}
          author={data.author}
          size={32}
        />
      }
      timestamp={data.timestamp}
      singleLine={Boolean(phrase) && !object && !references.length}
      {...behavior}
    >
      <span>{phrase ?? actor}</span>
      {!phrase && (
        <StyledSecondLine>
          <ActivityTitle activity={{ ...activity, references: [] }} />
        </StyledSecondLine>
      )}
      {object && <ActivityRevisionObject object={object} />}
      {!object && references.length > 0 && (
        <StyledSecondLine>
          <AnyReference data={references} plain />
        </StyledSecondLine>
      )}
      {'opensDialog' in behavior && (
        <ActivityRevisionPreview activity={activity} />
      )}
    </ActivityRowShell>
  );
};

const Actor = ({ data }: { data: ProjectActivityModel }) => (
  <>
    <b>
      {data.systemActor || data.author ? (
        <ActorName systemActor={data.systemActor} author={data.author} />
      ) : (
        <T keyName="activity_group_unknown_author" />
      )}
    </b>
    {data.impersonatedBy && (
      <Box component="span" color="text.secondary" ml={0.5}>
        <T
          keyName="activity_impersonated_by"
          params={{ name: data.impersonatedBy.name }}
        />
      </Box>
    )}
  </>
);
