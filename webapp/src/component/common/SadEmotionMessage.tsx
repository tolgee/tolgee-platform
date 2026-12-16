import { styled, Typography } from '@mui/material';
import Box from '@mui/material/Box';
import { SleepyMouseImage } from 'tg.component/common/SleepyMouseImage';

const StyledText = styled('div')`
  opacity: 0.8;
  padding-top: ${({ theme }) => theme.spacing(4)};
`;

export type SadEmotionMessageProps = {
  hint?: React.ReactNode;
  hideImage?: boolean;
};

export const SadEmotionMessage: React.FC<
  React.PropsWithChildren<SadEmotionMessageProps>
> = (props) => {
  return (
    <Box
      display="flex"
      justifyContent="center"
      flexDirection="column"
      alignItems="center"
    >
      {props.children && (
        <StyledText>
          <Typography>{props.children}</Typography>
        </StyledText>
      )}
      {!props.hideImage && (
        <Box mt={3} maxWidth="100%">
          <SleepyMouseImage />
        </Box>
      )}
      {props.hint && <Box py={4}>{props.hint}</Box>}
    </Box>
  );
};
