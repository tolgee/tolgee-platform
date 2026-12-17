import { IconButton, Tooltip } from '@mui/material';
import { useTranslate } from '@tolgee/react';
import { Link } from 'react-router-dom';

import { MessageChatSquare } from '@untitled-ui/icons-react';
import { LINKS } from 'tg.constants/links';
import { usePreferredOrganization } from 'tg.globalContext/helpers';

import { useAssistantInfo } from 'tg.ee.module/assistant/useAssistantInfo';

export const AssistantTopBarButton = () => {
  const { t } = useTranslate();
  const { preferredOrganization } = usePreferredOrganization();
  const info = useAssistantInfo(preferredOrganization?.id);

  if (!info.data?.enabled) {
    return null;
  }

  return (
    <Tooltip
      title={t('assistant_title', 'AI assistant')}
      placement="bottom-end"
      disableInteractive
    >
      <IconButton
        color="inherit"
        component={Link}
        to={LINKS.ASSISTANT.build()}
        aria-label={t('assistant_title', 'AI assistant')}
        data-cy="assistant-top-bar-button"
        sx={{ width: 40, height: 40 }}
      >
        <MessageChatSquare width={20} height={20} />
      </IconButton>
    </Tooltip>
  );
};
