import { Avatar } from '@mui/material';
import { Stars } from 'tg.component/CustomIcons';

export const AssistantMark = ({ size = 28 }: { size?: number }) => (
  <Avatar
    sx={{
      width: size,
      height: size,
      bgcolor: 'primary.main',
      color: 'primary.contrastText',
    }}
  >
    <Stars width={size * 0.6} height={size * 0.6} />
  </Avatar>
);
