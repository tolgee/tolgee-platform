import React from 'react';
import { styled } from '@mui/material';

import { AutoAvatar } from 'tg.component/common/avatar/AutoAvatar';
import { AppIcon, isRenderableAppIcon } from 'tg.component/apps/AppIcon';

type AutoAvatarOwnerType = React.ComponentProps<typeof AutoAvatar>['ownerType'];

const IDENTICON_SEEDED_BY_ENTITY_ID: AutoAvatarOwnerType = 'USER';

const StyledTile = styled('div')`
  border-radius: 10px;
  background: ${({ theme }) => theme.palette.tile.background};
  border: 1px solid ${({ theme }) => theme.palette.divider};
  display: grid;
  place-items: center;
  flex: none;
  overflow: hidden;
`;

type Props = {
  /** Emoji or image URL renders; a native icon name falls back to the avatar. */
  icon?: string | null;
  name: string;
  /** Stable identity for the fallback, so it doesn't change when the app is renamed. */
  appId: string;
  size?: number;
};

export const AppAvatar = ({ icon, name, appId, size = 42 }: Props) => {
  return (
    <StyledTile style={{ width: size, height: size }}>
      {icon && isRenderableAppIcon(icon) ? (
        <AppIcon icon={icon} size={Math.round(size * 0.55)} />
      ) : (
        <AutoAvatar
          entityId={`APP-${appId}`}
          size={size}
          ownerName={name}
          ownerType={IDENTICON_SEEDED_BY_ENTITY_ID}
        />
      )}
    </StyledTile>
  );
};
