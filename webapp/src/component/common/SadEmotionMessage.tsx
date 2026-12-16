import { styled, Typography, useTheme } from '@mui/material';
import Box from '@mui/material/Box';
import {
  communityEmptyMouseDarkUrl,
  communityEmptyMouseLightUrl,
} from '@tginternal/library/illustrations';

const StyledImage = styled('img')`
  opacity: 0.6;
  max-width: 100%;
  margin-top: ${({ theme }) => theme.spacing(3)};
`;

const StyledText = styled('div')`
  opacity: 0.8;
  padding-top: ${({ theme }) => theme.spacing(4)};
`;

export type SadEmotionMessageProps = {
  hint?: React.ReactNode;
  height?: string;
};

export const SadEmotionMessage: React.FC<
  React.PropsWithChildren<SadEmotionMessageProps>
> = (props) => {
  const theme = useTheme();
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
      {props.height !== '0px' && (
        <StyledImage
          src={
            theme.palette.mode === 'dark'
              ? communityEmptyMouseDarkUrl
              : communityEmptyMouseLightUrl
          }
          draggable="false"
          height={props.height || '200px'}
        />
      )}
      {props.hint && <Box py={4}>{props.hint}</Box>}
    </Box>
  );
};
