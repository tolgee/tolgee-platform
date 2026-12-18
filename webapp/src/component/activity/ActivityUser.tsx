import { Box, styled } from '@mui/material';
import { useTranslate } from '@tolgee/react';

import { ActorAvatar, ActorName } from 'tg.component/activity/SystemActor';
import { useDateFormatter } from 'tg.hooks/useLocale';
import { ActivityModel } from './types';

const StyledContainer = styled('div')`
  display: grid;
  grid-template-columns: auto 1fr;
  grid-template-rows: auto 1fr;
  gap: 2px 5px;
  align-items: start;
  grid-template-areas:
    'avatar user'
    'avatar time';
`;

const StyledAvatar = styled(Box)`
  margin-top: 8px;
`;

const StyledTime = styled('div')`
  display: flex;
  font-size: 11px;
`;

const StyledImpersonator = styled('span')(({ theme }) => ({
  ...theme.typography.caption,
  color: theme.palette.text.secondary,
  marginLeft: theme.spacing(0.5),
}));

const StyledUser = styled(Box)`
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
`;

type Props = {
  item: ActivityModel;
  onlyTime?: boolean;
  fullActorLabel?: boolean;
};

export const ActivityUser: React.FC<React.PropsWithChildren<Props>> = ({
  item,
  onlyTime,
  fullActorLabel,
}) => {
  const date = new Date(item.timestamp);
  const formatDate = useDateFormatter();
  const { t } = useTranslate();

  const systemActor = item.systemActor;

  return (
    <StyledContainer>
      {(systemActor || item.author) && (
        <StyledAvatar gridArea="avatar">
          <ActorAvatar
            systemActor={systemActor}
            author={item.author}
            gitProvider={(item.params as { provider?: string })?.provider}
          />
        </StyledAvatar>
      )}
      <StyledUser gridArea="user">
        <ActorName
          systemActor={systemActor}
          author={item.author}
          full={fullActorLabel}
        />
        {item.impersonatedBy && (
          <StyledImpersonator>
            {t('activity_impersonated_by', {
              name: item.impersonatedBy.name,
            })}
          </StyledImpersonator>
        )}
      </StyledUser>
      <Box gridArea="time">
        <StyledTime>
          {!onlyTime && formatDate(date) + ' '}
          {formatDate(date, {
            hour: 'numeric',
            minute: 'numeric',
          })}
        </StyledTime>
      </Box>
    </StyledContainer>
  );
};
