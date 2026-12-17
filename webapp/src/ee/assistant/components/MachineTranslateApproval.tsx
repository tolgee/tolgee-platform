import { ReactNode, useState } from 'react';
import { Box, Button, Collapse, Skeleton, Typography } from '@mui/material';
import { ChevronDown, ChevronUp } from '@untitled-ui/icons-react';
import { useTranslate } from '@tolgee/react';

import { useApiQuery } from 'tg.service/http/useQueryApi';
import { AvatarImg } from 'tg.component/common/avatar/AvatarImg';
import { LanguageValue } from 'tg.component/languages/LanguageValue';
import { AssistantToolCall } from 'tg.ee.module/assistant/assistantEvents';

import { CodeBlock } from 'tg.ee.module/assistant/components/CodeBlock';

type Props = {
  toolCall: AssistantToolCall;
  fallback: ReactNode;
};

export const MachineTranslateApproval = ({ toolCall, fallback }: Props) => {
  const { t } = useTranslate();
  const [detailsOpen, setDetailsOpen] = useState(false);
  const projectId = toolCall.arguments.projectId;
  const validProjectId = typeof projectId === 'number' ? projectId : undefined;
  const tags: unknown = toolCall.arguments.targetLanguageTags;
  const options = {
    retry: false,
    onError: () => undefined,
    enabled: validProjectId !== undefined,
  };
  const project = useApiQuery({
    url: '/v2/projects/{projectId}',
    method: 'get',
    path: { projectId: validProjectId! },
    options,
  });
  const languages = useApiQuery({
    url: '/v2/projects/{projectId}/languages',
    method: 'get',
    path: { projectId: validProjectId! },
    query: { size: 1000 },
    options,
  });

  if (
    validProjectId === undefined ||
    !Array.isArray(tags) ||
    project.isError ||
    languages.isError
  ) {
    return <>{fallback}</>;
  }

  return (
    <Box data-cy="assistant-approval-machine-translate" mt={1}>
      <Box display="flex" alignItems="center" gap={1}>
        {project.data ? (
          <>
            <AvatarImg
              owner={{
                name: project.data.name,
                avatar: project.data.avatar,
                type: 'PROJECT',
                id: project.data.id,
              }}
              size={24}
            />
            <Typography fontSize={14}>{project.data.name}</Typography>
          </>
        ) : (
          <>
            <Skeleton variant="rounded" width={24} height={24} />
            <Skeleton width={120} />
          </>
        )}
      </Box>
      <Box display="flex" flexWrap="wrap" gap={2} mt={1}>
        {tags.map((tag) => {
          const tagText = String(tag);
          if (!languages.data) {
            return <Skeleton key={tagText} width={80} />;
          }
          const language = languages.data._embedded?.languages?.find(
            (l) => l.tag === tagText
          );
          return (
            <Typography key={tagText} fontSize={14} component="div">
              {language ? <LanguageValue language={language} /> : tagText}
            </Typography>
          );
        })}
      </Box>
      <Typography fontSize={14} color="text.secondary" mt={1}>
        {t(
          'assistant_approval_mt_overwrite',
          'Existing translations of these keys in these languages will be replaced.'
        )}
      </Typography>
      <Typography fontSize={14} color="text.secondary">
        {t(
          'assistant_approval_mt_credits',
          'This uses machine translation credits.'
        )}
      </Typography>
      <Button
        size="small"
        color="inherit"
        sx={{ mt: 0.5, ml: -1 }}
        endIcon={
          detailsOpen ? (
            <ChevronUp width={16} height={16} />
          ) : (
            <ChevronDown width={16} height={16} />
          )
        }
        onClick={() => setDetailsOpen((open) => !open)}
      >
        {t('assistant_approval_details', 'Details')}
      </Button>
      <Collapse in={detailsOpen}>
        <CodeBlock
          language="JSON"
          code={JSON.stringify(toolCall.arguments, null, 2)}
          maxHeight={320}
        />
      </Collapse>
    </Box>
  );
};
