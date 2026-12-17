import { components } from 'tg.service/apiSchema.generated';
import { Channel } from 'tg.views/userSettings/notifications/ChannelRow';
import {
  channelValue,
  NotificationKind,
  Settings,
} from 'tg.views/userSettings/notifications/useNotificationKinds';

export type ProjectSettings =
  components['schemas']['NotificationProjectSettingsModel'];
export type Overrides = Record<string, Record<string, boolean>>;

export const followsGlobalSettings = (project: ProjectSettings) =>
  !project.muted &&
  !project.languageIds &&
  Object.keys(project.overrides ?? {}).length === 0;

export const selectedLanguages = (project: ProjectSettings) =>
  project.languageIds
    ? project.availableLanguages.filter((l) =>
        project.languageIds!.includes(l.id)
      )
    : project.availableLanguages;

export const isSummaryEmail = (kind: NotificationKind, channel: Channel) =>
  channel === 'EMAIL' && kind.emailedInSummary;

/** The same rule as SettingsSnapshot.isEnabled on the server. */
export const effectiveValue = (
  kind: NotificationKind,
  channel: Channel,
  settings: Settings,
  overrides: Overrides
) => {
  const global = channelValue(settings[kind.settingsKey], channel);
  const override = overrides[kind.group]?.[channel];
  if (isSummaryEmail(kind, channel)) {
    return override ?? global;
  }
  return global && (override ?? true);
};
