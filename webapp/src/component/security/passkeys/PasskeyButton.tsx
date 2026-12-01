import { ComponentProps } from 'react';
import { Button, CircularProgress } from '@mui/material';
import { Fingerprint01 } from '@untitled-ui/icons-react';

type Props = ComponentProps<typeof Button> & {
  pending?: boolean;
  iconPosition?: 'start' | 'end';
};

export const PasskeyButton = ({
  pending = false,
  iconPosition = 'start',
  disabled,
  ...props
}: Props) => {
  const icon = pending ? (
    <CircularProgress size={18} color="inherit" />
  ) : (
    <Fingerprint01 width={20} height={20} />
  );
  return (
    <Button
      disabled={disabled || pending}
      startIcon={iconPosition === 'start' ? icon : undefined}
      endIcon={iconPosition === 'end' ? icon : undefined}
      {...props}
    />
  );
};
