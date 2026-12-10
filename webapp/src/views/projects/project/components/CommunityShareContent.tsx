import { useState } from 'react';
import { Box, Tab, Tabs } from '@mui/material';
import { useTranslate } from '@tolgee/react';

import { FieldLabel } from 'tg.component/FormField';
import { ClipboardCopyInput } from 'tg.component/common/ClipboardCopyInput';
import { LINKS, PARAMS } from 'tg.constants/links';

const BADGE_URL = 'https://docs.tolgee.io/img/badges/translate-with-tolgee.svg';

type Format = 'markdown' | 'html';

type Props = {
  projectId: number;
};

export const CommunityShareContent = ({ projectId }: Props) => {
  const { t } = useTranslate();
  const [format, setFormat] = useState<Format>('markdown');

  const pageUrl = LINKS.PROJECT_COMMUNITY.buildWithOrigin({
    [PARAMS.PROJECT_ID]: projectId,
  });

  const snippets: Record<Format, string> = {
    markdown: `[![Translate with Tolgee](${BADGE_URL})](${pageUrl})`,
    html: `<a href="${pageUrl}" target="_blank" rel="noopener"><img src="${BADGE_URL}" alt="Translate with Tolgee" height="28"></a>`,
  };

  return (
    <Box display="grid" gap={3}>
      <Box>
        <FieldLabel>
          {t('community_share_link_label', 'Project page link')}
        </FieldLabel>
        <ClipboardCopyInput
          value={pageUrl}
          inputProps={{ 'data-cy': 'community-share-link' }}
        />
      </Box>
      <Box>
        <FieldLabel>{t('community_share_badge_label', 'Badge')}</FieldLabel>
        <Box
          p={2}
          mb={1}
          borderRadius="8px"
          bgcolor="emphasis.50"
          display="flex"
          justifyContent="center"
        >
          <img src={BADGE_URL} alt="Translate with Tolgee" height={28} />
        </Box>
        <Tabs
          value={format}
          onChange={(_, value: Format) => setFormat(value)}
          sx={{ mb: 1 }}
        >
          <Tab
            value="markdown"
            label={t('community_share_markdown', 'Markdown')}
            data-cy="community-share-tab-markdown"
          />
          <Tab
            value="html"
            label={t('community_share_html', 'HTML')}
            data-cy="community-share-tab-html"
          />
        </Tabs>
        <ClipboardCopyInput
          value={snippets[format]}
          inputProps={{ 'data-cy': 'community-share-snippet' }}
        />
      </Box>
    </Box>
  );
};
