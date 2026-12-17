import React from 'react';
import { Box, ButtonBase, Link, styled, Typography } from '@mui/material';
import { useTranslate } from '@tolgee/react';
import { Link as RouterLink } from 'react-router-dom';

import { LINKS } from 'tg.constants/links';

import { AssistantMark } from 'tg.ee.module/assistant/components/AssistantMark';
import { RecentConversations } from 'tg.ee.module/assistant/components/RecentConversations';

const StyledPromptButton = styled(ButtonBase)`
  text-align: left;
  justify-content: flex-start;
  align-items: flex-start;
  padding: 14px 16px;
  min-height: 64px;
  border-radius: 12px;
  border: 1px solid ${({ theme }) => theme.palette.divider};
  background: ${({ theme }) => theme.palette.background.paper};
  font: inherit;
  font-size: 15px;
  color: ${({ theme }) => theme.palette.text.primary};
  transition: border-color 0.15s, background 0.15s;
  &:hover,
  &:focus-visible {
    border-color: ${({ theme }) => theme.palette.primary.main};
    background: ${({ theme }) => theme.palette.emphasis[50]};
  }
`;

type Props = {
  welcome: boolean;
  firstName?: string;
  organizationId: number;
  input: React.ReactNode;
  onSend: (message: string) => void;
  onOpen: (conversationId: number) => void;
};

export const EmptyState = ({
  welcome,
  firstName,
  organizationId,
  input,
  onSend,
  onOpen,
}: Props) => {
  const { t } = useTranslate();

  // The prompt text is sent to the model, so it must not carry in-context markers
  const noWrap = { noWrap: true };
  const prompts = welcome
    ? [
        t(
          'assistant_prompt_setup_react',
          'Set up a project for my React app',
          noWrap
        ),
        t(
          'assistant_prompt_import_files',
          'I already have translation files to import',
          noWrap
        ),
        t(
          'assistant_prompt_find_project',
          'Find a project my team already uses',
          noWrap
        ),
        t(
          'assistant_prompt_coding_agent',
          'Connect Tolgee to my coding agent',
          noWrap
        ),
      ]
    : [
        t(
          'assistant_prompt_missing_german',
          'Find keys that are missing a German translation',
          noWrap
        ),
        t(
          'assistant_prompt_translate_czech',
          'Translate everything untranslated into Czech',
          noWrap
        ),
        t('assistant_prompt_add_french', 'Add French to this project', noWrap),
        t(
          'assistant_prompt_integrate',
          'Help me integrate Tolgee into my app',
          noWrap
        ),
      ];

  return (
    <Box sx={{ pt: { xs: 5, md: welcome ? 10 : 9 } }}>
      <Box display="flex" alignItems="center" gap={1.5} mb={welcome ? 2 : 3}>
        <AssistantMark size={40} />
        <Typography variant="h4" component="h1" fontSize={30}>
          {!welcome && t('assistant_empty_title', 'What do you want to do?')}
          {welcome &&
            firstName &&
            t('assistant_welcome_title', 'Welcome to Tolgee, {name}', {
              name: firstName,
            })}
          {welcome &&
            !firstName &&
            t('assistant_welcome_title_no_name', 'Welcome to Tolgee')}
        </Typography>
      </Box>
      {welcome && (
        <Typography fontSize={17} color="text.secondary" mb={4} maxWidth={620}>
          {t(
            'assistant_welcome_description',
            "I can find your team's project, or set up a new one with you: create it, add languages, bring in your texts and connect it to your app. What are you working on?"
          )}
        </Typography>
      )}
      {input}
      {welcome && (
        <Typography fontSize={13} color="text.secondary" mt={4} mb={1.5}>
          {t('assistant_welcome_prompts_title', 'Or start from one of these')}
        </Typography>
      )}
      <Box
        display="grid"
        gridTemplateColumns={{ xs: '1fr', sm: '1fr 1fr' }}
        gap={1.5}
        mt={welcome ? 0 : 3}
      >
        {prompts.map((prompt) => (
          <StyledPromptButton
            key={prompt}
            onClick={() => onSend(prompt)}
            data-cy="assistant-suggested-prompt"
          >
            {prompt}
          </StyledPromptButton>
        ))}
      </Box>
      <RecentConversations organizationId={organizationId} onOpen={onOpen} />
      {welcome && (
        <Box mt={4}>
          <Link
            component={RouterLink}
            to={LINKS.ROOT.build()}
            underline="hover"
            color="text.secondary"
            fontSize={14}
          >
            {t('assistant_welcome_skip', 'Skip for now and go to my projects')}
          </Link>
        </Box>
      )}
    </Box>
  );
};
