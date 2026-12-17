import { ButtonBase, Typography } from '@mui/material';
import { useTranslate } from '@tolgee/react';

import { useApiQuery } from 'tg.service/http/useQueryApi';
import { useTimeDistance } from 'tg.hooks/useTimeDistance';

import { AssistantCard } from 'tg.ee.module/assistant/components/AssistantCard';

type Props = {
  organizationId: number;
  onOpen: (conversationId: number) => void;
};

export const RecentConversations = ({ organizationId, onOpen }: Props) => {
  const { t } = useTranslate();
  const timeDistance = useTimeDistance();
  const conversations = useApiQuery({
    url: '/v2/organizations/{organizationId}/assistant/conversations',
    method: 'get',
    path: { organizationId },
    query: { size: 5 },
  });
  const items =
    conversations.data?._embedded?.assistantConversationSimpleModelList ?? [];

  if (!items.length) {
    return null;
  }

  return (
    <>
      <Typography fontSize={13} color="text.secondary" mt={5} mb={1}>
        {t('assistant_recent_conversations', 'Recent conversations')}
      </Typography>
      <AssistantCard>
        {items.map((item, i) => (
          <ButtonBase
            key={item.id}
            onClick={() => onOpen(item.id)}
            data-cy="assistant-recent-item"
            sx={{
              width: '100%',
              justifyContent: 'space-between',
              gap: 2,
              px: 2,
              py: 1.5,
              font: 'inherit',
              fontSize: 15,
              textAlign: 'left',
              borderTop: i ? '1px solid' : 'none',
              borderColor: 'divider',
              '&:hover': { bgcolor: 'action.hover' },
            }}
          >
            <span>{item.title}</span>
            {item.updatedAt && (
              <Typography
                component="span"
                fontSize={13}
                color="text.secondary"
                flexShrink={0}
              >
                {timeDistance(item.updatedAt)}
              </Typography>
            )}
          </ButtonBase>
        ))}
      </AssistantCard>
    </>
  );
};
