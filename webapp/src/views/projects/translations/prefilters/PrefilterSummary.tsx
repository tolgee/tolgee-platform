import { T } from '@tolgee/react';
import { Mail01 } from '@untitled-ui/icons-react';

import { PrefilterContainer } from 'tg.views/projects/translations/prefilters/ContainerPrefilter';

export const PrefilterSummary = () => (
  <PrefilterContainer
    icon={<Mail01 width={20} height={20} />}
    title={
      <span data-cy="translations-summary-prefilter">
        <T
          keyName="summary_filter_indicator_title"
          defaultValue="Summary email"
        />
      </span>
    }
    content={
      <T
        keyName="summary_filter_indicator_new_keys"
        defaultValue="New keys from your summary email"
      />
    }
  />
);
