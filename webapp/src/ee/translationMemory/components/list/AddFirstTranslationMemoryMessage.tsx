import React from 'react';
import { EmptyResourceMessage } from 'tg.component/common/EmptyResourceMessage';

export type AddFirstTranslationMemoryMessageProps = {
  onCreateClick?: () => void;
};

export const AddFirstTranslationMemoryMessage: React.VFC<
  AddFirstTranslationMemoryMessageProps
> = ({ onCreateClick }) => {
  return (
    <EmptyResourceMessage
      title={{
        keyName: 'translation_memories_list_empty_title',
      }}
      message={
        onCreateClick && {
          keyName: 'translation_memories_list_empty_message',
        }
      }
      button={{
        keyName: 'translation_memories_add_first_button',
        dataCy: 'translation-memories-empty-add-button',
        onClick: onCreateClick,
      }}
    />
  );
};
