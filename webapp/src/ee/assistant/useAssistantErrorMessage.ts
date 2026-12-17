import { useTranslate } from '@tolgee/react';

export const useAssistantErrorMessage = () => {
  const { t } = useTranslate();
  return (code: string) => {
    switch (code) {
      case 'cap_reached':
        return t(
          'assistant_error_cap_reached',
          "You've reached the monthly limit for the AI assistant. It resets at the start of next month."
        );
      case 'out_of_credits':
        return t(
          'assistant_error_out_of_credits',
          'Your organization has run out of credits. An organization owner can add more.'
        );
      case 'llm_error':
        return t(
          'assistant_error_llm',
          'The AI model did not respond. Try again, or start a new chat if this keeps happening.'
        );
      case 'server_busy':
        return t(
          'assistant_error_server_busy',
          'The AI assistant is busy right now. Try again in a moment.'
        );
      case 'tool_limit':
        return t(
          'assistant_error_tool_limit',
          'I stopped after too many steps in one go. Send a message to continue.'
        );
      case 'time_limit':
        return t(
          'assistant_error_time_limit',
          'This took too long, so I stopped. Send a message to continue.'
        );
      case 'conversation_busy':
        return t(
          'assistant_error_conversation_busy',
          'This conversation is busy in another tab. Wait a moment and try again.'
        );
      case 'not_enabled':
        return t(
          'assistant_error_not_enabled',
          'The AI assistant is not enabled for this organization.'
        );
      default:
        return t('assistant_error_generic', 'Something went wrong. Try again.');
    }
  };
};
