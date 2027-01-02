import React from 'react';
import { styled } from '@mui/material';
import { useTranslate } from '@tolgee/react';

import { components } from 'tg.service/apiSchema.generated';
import { useUserName } from 'tg.component/common/UserName';
import { MENTION_TOKEN } from 'tg.views/projects/translations/ToolsPanel/panels/Comments/mentions';

type SimpleUserAccountModel = components['schemas']['SimpleUserAccountModel'];

const StyledMention = styled('span')`
  color: ${({ theme }) => theme.palette.primary.main};
`;

type Props = {
  text: string;
  mentionedUsers: SimpleUserAccountModel[];
};

export const CommentText = ({ text, mentionedUsers }: Props) => {
  const { t } = useTranslate();
  const getUserName = useUserName();
  const parts = text.split(MENTION_TOKEN);

  return (
    <>
      {parts.map((part, index) => {
        if (index % 2 === 0) {
          return <React.Fragment key={index}>{part}</React.Fragment>;
        }
        const user = mentionedUsers.find((u) => u.id === Number(part));
        return (
          <StyledMention
            key={index}
            data-cy="comment-mention"
            data-cy-user-id={part}
          >
            @
            {user
              ? getUserName(user)
              : t('translation_comment_mention_unknown_user')}
          </StyledMention>
        );
      })}
    </>
  );
};
