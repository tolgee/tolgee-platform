import { memo } from 'react';
import { Box } from '@mui/material';
import ReactMarkdown from 'react-markdown';

import { MarkdownLink } from 'tg.component/common/MarkdownLink';

import { CodeBlock } from 'tg.ee.module/assistant/components/CodeBlock';

export const MarkdownMessage = memo(function MarkdownMessage({
  text,
}: {
  text: string;
}) {
  return (
    <Box
      sx={{
        overflowWrap: 'anywhere',
        '& > :first-child': { mt: 0 },
        '& > :last-child': { mb: 0 },
        '& h1, & h2, & h3, & h4': { fontSize: 17, fontWeight: 500, mb: 1 },
        '& code': {
          px: 0.5,
          borderRadius: 1,
          bgcolor: 'action.hover',
          fontSize: 14,
        },
        '& blockquote': {
          mx: 0,
          pl: 1.5,
          borderLeft: '3px solid',
          borderColor: 'divider',
          color: 'text.secondary',
        },
      }}
    >
      <ReactMarkdown
        disallowedElements={['img']}
        components={{
          a: MarkdownLink,
          pre: ({ children }) => <>{children}</>,
          code: ({ inline, className, children }) => {
            if (inline) {
              return <code className={className}>{children}</code>;
            }
            return (
              <CodeBlock
                language={/language-(\w+)/.exec(className ?? '')?.[1]}
                code={String(children).replace(/\n$/, '')}
              />
            );
          },
        }}
      >
        {text}
      </ReactMarkdown>
    </Box>
  );
});
