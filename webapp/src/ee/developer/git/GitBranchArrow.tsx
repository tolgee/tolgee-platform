import { useTheme } from '@mui/material';
import { ArrowRight } from '@untitled-ui/icons-react';

export const GitBranchArrow = () => {
  const theme = useTheme();

  return (
    <ArrowRight
      width={16}
      height={16}
      color={theme.palette.text.secondary}
      style={{ flexShrink: 0 }}
      aria-hidden
    />
  );
};
