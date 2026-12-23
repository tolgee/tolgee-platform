import { Box, styled } from '@mui/material';
import { Activity, Reference } from './types';
import { AnyReference } from './references/AnyReference';

const StyledContainer = styled('div')`
  display: flex;
  gap: 5px;
  overflow: hidden;
`;

const StyledText = styled(Box)`
  white-space: nowrap;
`;

type Props = {
  activity: Activity;
};

export const ActivityTitle: React.FC<React.PropsWithChildren<Props>> = ({
  activity,
}) => {
  let references = 0;
  const filteredReferences: Reference[] = [];
  const titleReferences = activity.options?.titleReferences;

  activity.references.forEach((ref) => {
    references += 1;
    if (!titleReferences || titleReferences.includes(ref.type)) {
      filteredReferences.push(ref);
    }
  });

  let titleParameters = {
    references,
    KeyCount: 0,
    TranslationCount: 0,
    KeyMeta: 0,
    KeyMetaCount: 0,
  };

  Object.entries(activity.counts || {}).forEach(([entity, value]) => {
    titleParameters[`${entity}Count`] = value;
  });

  titleParameters = { ...titleParameters, ...activity?.params };

  const title = activity.translation;

  return (
    <StyledContainer>
      <StyledText
        data-cy="activity-title"
        data-cy-key-count={titleParameters.KeyCount}
        data-cy-translation-count={titleParameters.TranslationCount}
      >
        {title?.(titleParameters) || activity.type}
      </StyledText>
      <AnyReference data={filteredReferences} />
    </StyledContainer>
  );
};
