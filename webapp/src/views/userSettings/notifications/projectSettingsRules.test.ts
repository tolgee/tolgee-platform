import { describe, expect, it } from 'vitest';

import { effectiveValue } from 'tg.views/userSettings/notifications/projectSettingsRules';
import {
  NotificationKind,
  Settings,
} from 'tg.views/userSettings/notifications/useNotificationKinds';

const kind = ({
  emailedInSummary,
}: {
  emailedInSummary: boolean;
}): NotificationKind => ({
  group: 'NEW_KEYS',
  settingsKey: 'newKeys',
  label: '',
  description: '',
  emailedInSummary,
});

const settings = ({ inApp, email }: { inApp: boolean; email: boolean }) =>
  ({ newKeys: { inApp, email } } as unknown as Settings);

describe('effectiveValue', () => {
  it('a project can turn a summary email on although it is off globally', () => {
    expect(
      effectiveValue(
        kind({ emailedInSummary: true }),
        'EMAIL',
        settings({ inApp: true, email: false }),
        {
          NEW_KEYS: { EMAIL: true },
        }
      )
    ).toBe(true);
  });

  it('a summary email without a project override follows the global value', () => {
    expect(
      effectiveValue(
        kind({ emailedInSummary: true }),
        'EMAIL',
        settings({ inApp: true, email: false }),
        {}
      )
    ).toBe(false);
  });

  it('a project cannot turn on a channel that is off globally', () => {
    expect(
      effectiveValue(
        kind({ emailedInSummary: false }),
        'IN_APP',
        settings({ inApp: false, email: false }),
        {
          NEW_KEYS: { IN_APP: true },
        }
      )
    ).toBe(false);
  });

  it('a project can turn off a channel that is on globally', () => {
    expect(
      effectiveValue(
        kind({ emailedInSummary: false }),
        'IN_APP',
        settings({ inApp: true, email: false }),
        {
          NEW_KEYS: { IN_APP: false },
        }
      )
    ).toBe(false);
  });
});
