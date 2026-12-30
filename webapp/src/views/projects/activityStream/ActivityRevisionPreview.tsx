import { styled } from '@mui/material';
import { formatDiff } from 'tg.component/activity/formatTools';
import { Activity, Field } from 'tg.component/activity/types';

const StyledLine = styled('div')`
  flex-basis: 100%;
  min-width: 0;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
`;

export const ActivityRevisionPreview = ({
  activity,
}: {
  activity: Activity;
}) => {
  const fields = activity.entities
    .filter((e) => !e.fields.some(isNameOfNew))
    .flatMap((e) => e.fields);
  const field = fields.find((f) => f.name === 'text') ?? fields[0];
  const change = field && formatDiff({ ...field, diffEnabled: true });
  if (!change) return null;
  return <StyledLine data-cy="activity-revision-preview">{change}</StyledLine>;
};

const isNameOfNew = ({ name, value }: Field) => name === 'name' && !value.old;
