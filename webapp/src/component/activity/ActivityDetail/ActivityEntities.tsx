import { FunctionComponent } from 'react';
import { Box, styled } from '@mui/material';
import { Activity } from 'tg.component/activity/types';
import { formatDiff } from 'tg.component/activity/formatTools';
import { AnyReference } from 'tg.component/activity/references/AnyReference';

const StyledRow = styled(Box)`
  display: grid;
  grid-template-columns: minmax(160px, 0.8fr) minmax(0, 2fr);
  gap: ${({ theme }) => theme.spacing(0.5, 2)};
  padding: ${({ theme }) => theme.spacing(1)};
  font-size: ${({ theme }) => theme.typography.body2.fontSize};
  border-bottom: 1px solid ${({ theme }) => theme.palette.divider1};

  &:last-of-type {
    border-bottom: none;
  }

  ${({ theme }) => theme.breakpoints.down('sm')} {
    grid-template-columns: minmax(0, 1fr);
  }
`;

const StyledTitle = styled(Box)`
  min-width: 0;
`;

const StyledFields = styled(Box)`
  display: grid;
  align-content: start;
  gap: ${({ theme }) => theme.spacing(0.5)};
  min-width: 0;
  overflow-wrap: anywhere;
`;

const StyledField = styled(Box)`
  display: flex;
  flex-wrap: wrap;
  gap: ${({ theme }) => theme.spacing(0, 1)};
`;

const StyledLabel = styled('span')`
  color: ${({ theme }) => theme.palette.text.secondary};
`;

type Props = {
  activity: Activity;
  diffEnabled: boolean;
  showAllReferences?: boolean;
};

export const ActivityEntities: FunctionComponent<Props> = ({
  activity,
  diffEnabled,
  showAllReferences,
}) => {
  const entities = activity.entities.filter(
    (e) => e.fields.length || e.references.length
  );
  if (!entities.length) return null;

  return (
    <div>
      {entities.map((entity, i) => {
        const references = entity.references.filter(
          (ref) =>
            showAllReferences || entity.options.description?.includes(ref.type)
        );
        return (
          <StyledRow
            key={i}
            data-cy="activity-detail-entity"
            data-cy-type={entity.type}
          >
            <StyledTitle>
              <StyledLabel>{entity.options.label?.()}</StyledLabel>
              {references.length > 0 && (
                <AnyReference data={references} plain />
              )}
            </StyledTitle>
            <StyledFields>
              {entity.fields.map((field) => {
                const label = field.options.label;
                const value = formatDiff({ ...field, diffEnabled });
                return (
                  value && (
                    <StyledField
                      key={field.name}
                      data-cy="activity-detail-field"
                      data-cy-type={entity.type}
                      data-cy-field={field.name}
                    >
                      {label && <StyledLabel>{label()}</StyledLabel>}
                      <div>{value}</div>
                    </StyledField>
                  )
                );
              })}
            </StyledFields>
          </StyledRow>
        );
      })}
    </div>
  );
};
