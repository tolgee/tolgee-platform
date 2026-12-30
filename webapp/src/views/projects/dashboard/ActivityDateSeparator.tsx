import { Box, styled } from '@mui/material';
import { useTranslate } from '@tolgee/react';
import { useDateFormatter } from 'tg.hooks/useLocale';

const StyledContainer = styled('div')`
  grid-column: 1 / span 3;
  display: flex;
  align-items: center;
  position: sticky;
  padding: ${({ theme }) => theme.spacing(1, 0, 0.75)};
  transition: top 0.2s;
  z-index: 1;
`;

const StyledLine = styled(Box)`
  height: 1px;
  background: ${({ theme }) => theme.palette.divider};
  flex-grow: 1;
`;

const StyledDate = styled('div')`
  border: 1px solid ${({ theme }) => theme.palette.divider};
  border-radius: 12px;
  padding: 0px 10px;
  font-size: 14px;
`;

type Props = {
  date: Date;
  stickyTop?: number;
  background?: 'paper' | 'default';
};

export const ActivityDateSeparator: React.FC<
  React.PropsWithChildren<Props>
> = ({ date, stickyTop = 0, background = 'paper' }) => {
  const formatDate = useDateFormatter();
  const isToday = new Date().toLocaleDateString() === date.toLocaleDateString();
  const { t } = useTranslate();

  return (
    <StyledContainer
      sx={{ top: stickyTop, backgroundColor: `background.${background}` }}
    >
      <StyledLine maxWidth={16} />
      <StyledDate>
        {isToday ? t('activity_date_today') : formatDate(date)}
      </StyledDate>
      <StyledLine />
    </StyledContainer>
  );
};
