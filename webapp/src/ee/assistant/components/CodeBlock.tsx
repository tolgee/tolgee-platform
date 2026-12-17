import { Box, Button, Typography } from '@mui/material';
import { Copy01 } from '@untitled-ui/icons-react';
import { useTranslate } from '@tolgee/react';

import { useCopyWithFeedback } from 'tg.hooks/useCopyWithFeedback';

import { AssistantCard } from 'tg.ee.module/assistant/components/AssistantCard';

type Props = { language?: string; code: string; maxHeight?: number };

export const CodeBlock = ({ language, code, maxHeight }: Props) => {
  const { t } = useTranslate();
  const { copied, copyText } = useCopyWithFeedback();

  return (
    <AssistantCard sx={{ overflow: 'hidden', my: 1 }}>
      <Box
        display="flex"
        alignItems="center"
        px={1.5}
        py={0.5}
        sx={{
          borderBottom: '1px solid',
          borderColor: 'divider',
          bgcolor: 'emphasis.50',
        }}
      >
        <Typography fontSize={13} color="text.secondary" flexGrow={1}>
          {(language || t('assistant_code_label', 'Code')).toUpperCase()}
        </Typography>
        <Button
          size="small"
          startIcon={<Copy01 width={16} height={16} />}
          onClick={() => copyText(code)}
        >
          {copied
            ? t('assistant_code_copied', 'Copied')
            : t('assistant_code_copy', 'Copy')}
        </Button>
      </Box>
      <Box
        component="pre"
        sx={{
          m: 0,
          p: 1.5,
          fontSize: 13,
          lineHeight: 1.5,
          whiteSpace: 'pre-wrap',
          wordBreak: 'break-word',
          maxHeight,
          overflow: 'auto',
          fontFamily: 'ui-monospace, SFMono-Regular, Menlo, monospace',
        }}
      >
        {code}
      </Box>
    </AssistantCard>
  );
};
