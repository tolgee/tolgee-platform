# Webapp translation keys (work notifications)

All keys are in Tolgee: the webapp project, id 1 on app.tolgee.io, tag `draft: work-notifications`.
They have screenshots and related-key context (BigMeta). Only `summary_email_is_off` and `invalid_time_zone` have descriptions: `webapp/CLAUDE.md` asks for them since a later change on `main`.
Follow `webapp/CLAUDE.md` to add more. The API key is in the git-ignored `webapp/.env.development.local`.
This file lists the state on 2026-12-13. Tolgee is the source of truth for the texts.

## Not done yet

- Machine translation of `summary_email_is_off` and `invalid_time_zone`: the API key lacks the `translations.batch-machine` permission.
- Descriptions for the older keys.
- Remove the `draft: work-notifications` tag when the feature is released.

## Keys the code uses

| Key | English text |
| --- | --- |
| `activity_ai_translator_started_by` | <actor>Tolgee AI</actor> · <startedby>started by {name}</startedby> |
| `activity_ai_translator_started_by_tooltip` | Tolgee AI started by {name} |
| `activity_system_actor_ai_translator` | Tolgee AI |
| `development-test-clock-end-current-notifications` | End current notifications |
| `development-test-clock-jump-to-next-summary` | Jump to next summary |
| `development-test-clock-notifications-done` | Done |
| `invalid_time_zone` | This time zone is not valid. |
| `notification_filter_indicator_not_available` | This notification is not available to you |
| `notification_filter_indicator_not_available_hint` | It was sent to someone else or it no longer exists. Clear the filter to see all strings. |
| `notification_filter_indicator_title` | Notification |
| `notification_reason_low_score` | {count, plural, one {# low score} other {# low score} } |
| `notification_reason_not_reviewed` | {count, plural, one {# not reviewed} other {# not reviewed} } |
| `notification_reason_outdated` | {count, plural, one {# outdated} other {# outdated} } |
| `notification_reason_qa_issue` | {count, plural, one {# QA issue} other {# QA issues} } |
| `notification_work_new_keys` | {count, plural, one {# new key} other {# new keys} } |
| `notification_work_strings_to_check` | {count, plural, one {# string to check} other {# strings to check} } |
| `notification_work_suggestions` | {count, plural, one {# suggestion to decide} other {# suggestions to decide} } |
| `notifications-comment-added` | <b>{name}</b> added a comment |
| `notifications-comment-mention` | <b>{name}</b> mentioned you in a comment |
| `notifications-comment-reply` | <b>{name}</b> replied in a comment thread |
| `settings_notifications_all_comments_description` | All new comments in your languages |
| `settings_notifications_comments` | Comments |
| `settings_notifications_email_needs_frequency` | Choose how often the email is sent first |
| `settings_notifications_email_sent` | Email sent |
| `settings_notifications_email_sent_instantly` | Email sent instantly |
| `settings_notifications_group_my_work` | Work for you |
| `settings_notifications_group_projects` | Projects |
| `settings_notifications_languages_none` | No languages |
| `settings_notifications_mentions` | Mentions |
| `settings_notifications_mentions_and_replies_description` | Mentions and replies in your threads |
| `settings_notifications_my_work_languages_hint` | Covers the languages you can translate. You can change them for each project below. |
| `settings_notifications_new_keys` | New keys |
| `settings_notifications_new_keys_description` | Keys waiting for translation in your languages |
| `settings_notifications_off_globally` | Off in global settings |
| `settings_notifications_project_counts` | In-App {inApp} · Email {email} |
| `settings_notifications_project_dialog_cancel` | Cancel |
| `settings_notifications_project_dialog_email_sent_with_frequency` | Email sent: {frequency} |
| `settings_notifications_project_dialog_inherited_banner` | Settings inherited from Global settings |
| `settings_notifications_project_dialog_reset` | Reset to Global |
| `settings_notifications_project_dialog_save` | Save |
| `settings_notifications_project_dialog_title` | Project notifications |
| `settings_notifications_project_inherited` | Inherited global settings |
| `settings_notifications_project_mute_label` | Mute |
| `settings_notifications_project_muted` | Muted |
| `settings_notifications_project_needs_frequency` | Set how often the email is sent in global settings first |
| `settings_notifications_reset` | Reset to defaults |
| `settings_notifications_reset_confirm` | Reset |
| `settings_notifications_reset_message` | All notification settings, including custom project settings, will be reset to defaults. |
| `settings_notifications_reset_title` | Reset notification settings? |
| `settings_notifications_strings_to_check` | Strings to check |
| `settings_notifications_suggestions_to_decide` | Suggestions to decide |
| `settings_notifications_suggestions_to_decide_description` | Suggestions waiting for your decision |
| `settings_notifications_summary_at_eight` | at 8:00 ({timeZone}) · <link>Set timezone ↗</link> |
| `settings_notifications_summary_at_three_times` | at 8:00, 12:00, 16:00 ({timeZone}) · <link>Set timezone ↗</link> |
| `settings_notifications_summary_daily` | Every day |
| `settings_notifications_summary_hourly` | Every hour |
| `settings_notifications_summary_never` | Never |
| `settings_notifications_summary_three_times_a_day` | 3 times a day |
| `settings_notifications_summary_weekly` | Every Monday |
| `settings_notifications_translations_to_check_description` | Outdated, not reviewed, with QA issues or a low AI score |
| `summary_email_is_off` | Pick how often the summary email is sent before you turn this email on. |
| `summary_filter_indicator_new_keys` | New keys from your summary email |
| `summary_filter_indicator_title` | Summary email |
| `user_profile_time_zone` | Time zone |

## Keys the code no longer uses

Delete them in Tolgee after the release. `development-test-clock-send-next-summary` is the exception: delete it by hand now.

- `development-test-clock-send-next-summary`
- `notification_work_translations_to_check`
- `settings_notifications_comments_description`
- `settings_notifications_group_summary_email`
- `settings_notifications_mentions_description`
- `settings_notifications_project_global`
- `settings_notifications_summary_frequency`
- `settings_notifications_summary_hint_daily`
- `settings_notifications_summary_hint_off`
- `settings_notifications_summary_hint_three_times`
- `settings_notifications_summary_hint_weekly`
- `settings_notifications_summary_off`
- `settings_notifications_translations_to_check`
