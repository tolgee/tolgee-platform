import { T } from '@tolgee/react';
import { Mail01 } from '@untitled-ui/icons-react';

import { PrefilterContainer } from 'tg.views/projects/translations/prefilters/ContainerPrefilter';
import { PrefilterType } from 'tg.views/projects/translations/prefilters/usePrefilter';

type Props = {
  type: NonNullable<PrefilterType['summary']>['type'];
};

const SummaryContent = ({ type }: Props) => {
  switch (type) {
    case 'TRANSLATIONS_TO_CHECK':
      return (
        <T
          keyName="summary_filter_indicator_translations_to_check"
          defaultValue="Strings to check from your summary email"
        />
      );
    case 'SUGGESTIONS':
      return (
        <T
          keyName="summary_filter_indicator_suggestions"
          defaultValue="Suggestions to decide from your summary email"
        />
      );
    case 'COMMENT_ADDED':
      return (
        <T
          keyName="summary_filter_indicator_comments"
          defaultValue="Comments from your summary email"
        />
      );
    default:
      return (
        <T
          keyName="summary_filter_indicator_new_keys"
          defaultValue="New keys from your summary email"
        />
      );
  }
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
    content={<SummaryContent type={type} />}
  />
);
