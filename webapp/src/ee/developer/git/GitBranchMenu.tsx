import { useState } from 'react';
import { IconButton, Menu, MenuItem } from '@mui/material';
import { useTranslate } from '@tolgee/react';
import { DotsVertical } from '@untitled-ui/icons-react';

import { GitBranchDialog } from 'tg.ee.module/developer/git/GitBranchDialog';
import { useDisconnectBranch } from 'tg.ee.module/developer/git/gitDisconnect';
import { components } from 'tg.service/apiSchema.generated';

type ConnectionModel = components['schemas']['GitRepositoryConnectionModel'];
type BranchModel = components['schemas']['GitBranchMappingModel'];

const MENU_BUTTON_SIZE = 34;

type Props = {
  connection: ConnectionModel;
  branch: BranchModel;
};

export const GitBranchMenu = ({ connection, branch }: Props) => {
  const { t } = useTranslate();
  const [anchor, setAnchor] = useState<HTMLElement | null>(null);
  const [configureOpen, setConfigureOpen] = useState(false);
  const disconnect = useDisconnectBranch(connection, branch);

  return (
    <>
      <IconButton
        size="small"
        sx={{
          width: MENU_BUTTON_SIZE,
          height: MENU_BUTTON_SIZE,
          justifySelf: 'end',
        }}
        onClick={(e) => setAnchor(e.currentTarget)}
        aria-label={t('git_branch_menu_label')}
        data-cy="git-branch-menu-button"
      >
        <DotsVertical width={20} height={20} />
      </IconButton>
      <Menu
        anchorEl={anchor}
        open={Boolean(anchor)}
        onClose={() => setAnchor(null)}
        anchorOrigin={{ vertical: 'bottom', horizontal: 'right' }}
        transformOrigin={{ vertical: 'top', horizontal: 'right' }}
      >
        <MenuItem
          onClick={() => {
            setAnchor(null);
            setConfigureOpen(true);
          }}
          data-cy="git-branch-menu-configure"
        >
          {t('git_branch_menu_configure')}
        </MenuItem>
        <MenuItem
          onClick={() => {
            setAnchor(null);
            disconnect();
          }}
          sx={{ color: 'error.main' }}
          data-cy="git-branch-menu-disconnect"
        >
          {t('git_disconnect_button')}
        </MenuItem>
      </Menu>
      {configureOpen && (
        <GitBranchDialog
          connection={connection}
          branch={branch}
          onClose={() => setConfigureOpen(false)}
        />
      )}
    </>
  );
};
