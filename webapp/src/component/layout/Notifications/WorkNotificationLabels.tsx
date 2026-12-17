import { ReactNode } from 'react';
import { T } from '@tolgee/react';
import { components } from 'tg.service/apiSchema.generated';

type NotificationModel = components['schemas']['NotificationModel'];
type WorkType =
  | 'NEW_KEYS'
  | 'TRANSLATIONS_TO_CHECK'
  | 'SUGGESTIONS'
  | 'COMMENT_ADDED';

const REASONS = ['OUTDATED', 'QA_ISSUE', 'LOW_SCORE', 'NOT_REVIEWED'] as const;
export type WorkReason = (typeof REASONS)[number];

const COUNT_LABELS: Record<WorkType, (count: number) => ReactNode> = {
  NEW_KEYS: (count) => (
    <T
      keyName="notification_work_new_keys"
      defaultValue="{count, plural, one {# new key} other {# new keys}}"
      params={{ count }}
    />
  ),
  TRANSLATIONS_TO_CHECK: (count) => (
    <T
      keyName="notification_work_strings_to_check"
      defaultValue="{count, plural, one {# string to check} other {# strings to check}}"
      params={{ count }}
    />
  ),
  SUGGESTIONS: (count) => (
    <T
      keyName="notification_work_suggestions"
      defaultValue="{count, plural, one {# suggestion to decide} other {# suggestions to decide}}"
      params={{ count }}
    />
  ),
  COMMENT_ADDED: (count) => (
    <T
      keyName="notification_work_comments"
      defaultValue="{count, plural, one {# new comment} other {# new comments}}"
      params={{ count }}
    />
  ),
};

const REASON_LABELS: Record<WorkReason, (count: number) => ReactNode> = {
  OUTDATED: (count) => (
    <T
      keyName="notification_reason_outdated"
      defaultValue="{count, plural, one {# outdated} other {# outdated}}"
      params={{ count }}
    />
  ),
  QA_ISSUE: (count) => (
    <T
      keyName="notification_reason_qa_issue"
      defaultValue="{count, plural, one {# QA issue} other {# QA issues}}"
      params={{ count }}
    />
  ),
  LOW_SCORE: (count) => (
    <T
      keyName="notification_reason_low_score"
      defaultValue="{count, plural, one {# low score} other {# low score}}"
      params={{ count }}
    />
  ),
  NOT_REVIEWED: (count) => (
    <T
      keyName="notification_reason_not_reviewed"
      defaultValue="{count, plural, one {# not reviewed} other {# not reviewed}}"
      params={{ count }}
    />
  ),
};

const ONLY_REASON_LABELS: Record<WorkReason, ReactNode> = {
  OUTDATED: (
    <T keyName="notification_reason_outdated_only" defaultValue="Outdated" />
  ),
  QA_ISSUE: (
    <T keyName="notification_reason_qa_issue_only" defaultValue="QA issues" />
  ),
  LOW_SCORE: (
    <T keyName="notification_reason_low_score_only" defaultValue="Low score" />
  ),
  NOT_REVIEWED: (
    <T
      keyName="notification_reason_not_reviewed_only"
      defaultValue="Not reviewed"
    />
  ),
};

const SUMMARY_LABELS: Record<WorkType, ReactNode> = {
  NEW_KEYS: (
    <T
      keyName="summary_filter_indicator_new_keys"
      defaultValue="New keys from your summary email"
    />
  ),
  TRANSLATIONS_TO_CHECK: (
    <T
      keyName="summary_filter_indicator_translations_to_check"
      defaultValue="Strings to check from your summary email"
    />
  ),
  SUGGESTIONS: (
    <T
      keyName="summary_filter_indicator_suggestions"
      defaultValue="Suggestions to decide from your summary email"
    />
  ),
  COMMENT_ADDED: (
    <T
      keyName="summary_filter_indicator_comments"
      defaultValue="Comments from your summary email"
    />
  ),
};

export const workSummaryLabel = (type: string) =>
  SUMMARY_LABELS[type as WorkType];

export const workCountLabel = (
  type: NotificationModel['type'],
  count: number
) => COUNT_LABELS[type as WorkType]?.(count);

export const workReasonLabel = (reason: WorkReason, count: number) =>
  REASON_LABELS[reason](count);

export const workOnlyReasonLabel = (reason: WorkReason) =>
  ONLY_REASON_LABELS[reason];

export const workReasons = (notification: NotificationModel): WorkReason[] =>
  REASONS.filter((r) => notification.reasonCounts?.[r]);
