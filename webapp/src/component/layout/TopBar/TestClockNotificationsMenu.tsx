import { useState } from 'react';
import { IconButton, Menu, MenuItem } from '@mui/material';
import { DotsVertical } from '@untitled-ui/icons-react';
import { T } from '@tolgee/react';

import { useApiMutation } from 'tg.service/http/useQueryApi';
import { messageService } from 'tg.service/MessageService';

type Props = {
  userId: number;
};

export const TestClockNotificationsMenu = ({ userId }: Props) => {
  const [anchor, setAnchor] = useState<HTMLElement | null>(null);

  const endCurrent = useApiMutation({
    url: '/internal/notifications/end-current/{userId}' as any,
    method: 'post',
  });
  const jumpToNextSummary = useApiMutation({
    url: '/internal/notifications/next-summary/{userId}' as any,
    method: 'post',
  });
  const processNow = useApiMutation({
    url: '/internal/notifications/process-now' as any,
    method: 'post',
  });

  const run = async (mutation: typeof endCurrent) => {
    setAnchor(null);
    await mutation.mutateAsync({ path: { userId } } as any);
    messageService.success(
      <T
        keyName="development-test-clock-notifications-done"
        defaultValue="Done"
      />
    );
  };

  return (
    <>
      <IconButton
        size="small"
        color="inherit"
        onClick={(e) => setAnchor(e.currentTarget)}
        data-cy="test-clock-notifications-menu"
      >
        <DotsVertical width={18} height={18} />
      </IconButton>
      <Menu
        anchorEl={anchor}
        open={Boolean(anchor)}
        onClose={() => setAnchor(null)}
      >
        <MenuItem
          onClick={() => run(processNow)}
          data-cy="test-clock-process-notifications"
        >
          <T
            keyName="development-test-clock-process-notifications"
            defaultValue="Process notifications now"
          />
        </MenuItem>
        <MenuItem
          onClick={() => run(endCurrent)}
          data-cy="test-clock-end-current-notifications"
        >
          <T
            keyName="development-test-clock-end-current-notifications"
            defaultValue="End current notifications"
          />
        </MenuItem>
        <MenuItem
          onClick={() => run(jumpToNextSummary)}
          data-cy="test-clock-jump-to-next-summary"
        >
          <T
            keyName="development-test-clock-jump-to-next-summary"
            defaultValue="Jump to next summary"
          />
        </MenuItem>
      </Menu>
    </>
  );
};
