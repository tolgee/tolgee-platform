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

export const isGlobalProject = (project: ProjectSettings) =>
  !project.muted &&
  !project.languageIds &&
  Object.keys(project.overrides ?? {}).length === 0;

export const selectedLanguages = (project: ProjectSettings) =>
  project.languageIds
    ? project.availableLanguages.filter((l) =>
        project.languageIds!.includes(l.id)
      )
    : project.availableLanguages;

export const defaultValue = (
  kind: NotificationKind,
  channel: Channel,
  project: ProjectSettings
) => project.defaults[kind.group]?.[channel] ?? true;

export const effectiveValue = (
  kind: NotificationKind,
  channel: Channel,
  settings: Settings,
  project: ProjectSettings,
  overrides: Overrides
) =>
  channelValue(settings[kind.settingsKey], channel) &&
  (overrides[kind.group]?.[channel] ?? defaultValue(kind, channel, project));
