import { styled, useTheme } from '@mui/material';
import {
  sleepyMouseDarkUrl,
  sleepyMouseLightUrl,
} from '@tginternal/library/illustrations';

const StyledImage = styled('img')`
  height: 200px;
  max-width: 100%;
  object-fit: contain;
  opacity: 0.6;
`;

export const SleepyMouseImage = () => {
  const theme = useTheme();
  return (
    <StyledImage
      src={
        theme.palette.mode === 'dark' ? sleepyMouseDarkUrl : sleepyMouseLightUrl
      }
      alt=""
      draggable={false}
    />
  );
};
