import { T } from '@tolgee/react';
import { Mail01 } from '@untitled-ui/icons-react';

import { workSummaryLabel } from 'tg.component/layout/Notifications/WorkNotificationLabels';
import { PrefilterContainer } from 'tg.views/projects/translations/prefilters/ContainerPrefilter';
import { PrefilterType } from 'tg.views/projects/translations/prefilters/usePrefilter';

type Props = {
  type: NonNullable<PrefilterType['summary']>['type'];
};

export const PrefilterSummary = ({ type }: Props) => (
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
    content={workSummaryLabel(type)}
  />
);
