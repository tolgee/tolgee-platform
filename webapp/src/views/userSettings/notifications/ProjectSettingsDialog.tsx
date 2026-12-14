import { useState } from 'react';
import { useQueryClient } from 'react-query';
import {
  Box,
  Button,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  styled,
} from '@mui/material';
import { T, useTranslate } from '@tolgee/react';

import { matchUrlPrefix, useApiMutation } from 'tg.service/http/useQueryApi';
import { messageService } from 'tg.service/MessageService';
import { LanguagesSelect } from 'tg.component/common/form/LanguagesSelect/LanguagesSelect';
import {
  Channel,
  ChannelRow,
} from 'tg.views/userSettings/notifications/ChannelRow';
import { StyledSectionTitle } from 'tg.views/userSettings/notifications/notificationsTableStyles';
import { ChannelColumnHeaders } from 'tg.views/userSettings/notifications/ChannelColumnHeaders';
import { EmailSentLabel } from 'tg.views/userSettings/notifications/EmailSentLabel';
import { useFrequencyLabels } from 'tg.views/userSettings/notifications/WorkEmailFrequencyRow';
import {
  channelValue,
  NotificationKind,
  useNotificationKinds,
} from 'tg.views/userSettings/notifications/useNotificationKinds';
import {
  NOTIFICATION_SETTINGS_PREFIX,
  useNotificationSettings,
} from 'tg.views/userSettings/notifications/useNotificationSettings';
import {
  effectiveValue,
  isGlobalProject,
  isSummaryEmail,
  Overrides,
  ProjectSettings,
  selectedLanguages,
} from 'tg.views/userSettings/notifications/projectSettingsRules';

const StyledInheritedBanner = styled('div')`
  display: flex;
  align-items: center;
  gap: ${({ theme }) => theme.spacing(1)};
  background: ${({ theme }) => theme.palette.tokens.secondary._states.selected};
  color: ${({ theme }) => theme.palette.text.primary};
  font-size: 14px;
  padding: ${({ theme }) => theme.spacing(0.5, 3)};
`;

const StyledDialogGrid = styled(Box)`
  display: grid;
  grid-template-columns: 1fr 72px 72px;
  row-gap: ${({ theme }) => theme.spacing(1.5)};
  padding-top: ${({ theme }) => theme.spacing(2)};
  padding-right: ${({ theme }) => theme.spacing(2)};
  align-items: center;
`;

type DialogProps = {
  project: ProjectSettings;
  onClose: () => void;
};

export const ProjectSettingsDialog = ({ project, onClose }: DialogProps) => {
  const { t } = useTranslate();
  const kinds = useNotificationKinds().filter((kind) =>
    project.availableGroups.includes(kind.group)
  );
  const workKinds = kinds.filter((kind) => kind.emailedInSummary);
  const frequencyLabels = useFrequencyLabels();
  const settings = useNotificationSettings().data;
  const [tags, setTags] = useState(
    selectedLanguages(project).map((l) => l.tag)
  );
  const [overrides, setOverrides] = useState<Overrides>(
    project.overrides ?? {}
  );

  const queryClient = useQueryClient();
  const saveMutation = useApiMutation({
    url: '/v2/notification-settings/projects/{projectId}',
    method: 'put',
  });
  const resetMutation = useApiMutation({
    url: '/v2/notification-settings/projects/{projectId}',
    method: 'delete',
  });

  const allSelected = project.availableLanguages.every((l) =>
    tags.includes(l.tag)
  );
  const hasOverrides = Object.keys(overrides).length > 0;
  const draft = {
    muted: false,
    languageIds: allSelected
      ? undefined
      : project.availableLanguages
          .filter((l) => tags.includes(l.tag))
          .map((l) => l.id),
    overrides: hasOverrides ? overrides : undefined,
  };
  const isCustom = !isGlobalProject({ ...project, ...draft });

  const setOverride = (
    kind: NotificationKind,
    channel: Channel,
    on: boolean
  ) => {
    const { [channel]: _, ...rest } = overrides[kind.group] ?? {};
    const inherited =
      !settings || channelValue(settings[kind.settingsKey], channel);
    const forKind = on === inherited ? rest : { ...rest, [channel]: on };
    const { [kind.group]: __, ...others } = overrides;
    setOverrides(
      Object.keys(forKind).length
        ? { ...others, [kind.group]: forKind }
        : others
    );
  };

  const save = async () => {
    await saveMutation.mutateAsync({
      path: { projectId: project.projectId },
      content: {
        'application/json': draft,
      },
    });
    await done();
  };

  const resetToGlobal = async () => {
    await resetMutation.mutateAsync({
      path: { projectId: project.projectId },
    });
    await done();
  };

  const done = async () => {
    await queryClient.invalidateQueries(
      matchUrlPrefix(NOTIFICATION_SETTINGS_PREFIX)
    );
    messageService.success(
      <T keyName="settings_notifications_message_saved" />
    );
    onClose();
  };

  const busy = saveMutation.isLoading || resetMutation.isLoading;

  if (!settings) {
    return null;
  }

  const disabledReason = (kind: NotificationKind, channel: Channel) => {
    if (isSummaryEmail(kind, channel)) {
      return settings.summaryFrequency === 'OFF'
        ? t(
            'settings_notifications_project_needs_frequency',
            'Set how often the email is sent in global settings first'
          )
        : undefined;
    }
    return channelValue(settings[kind.settingsKey], channel)
      ? undefined
      : t('settings_notifications_off_globally', 'Off in global settings');
  };

  const channelState = (kind: NotificationKind, channel: Channel) => ({
    checked: effectiveValue(kind, channel, settings, overrides),
    disabledReason: disabledReason(kind, channel),
  });

  const renderRow = (kind: NotificationKind) => (
    <ChannelRow
      key={kind.group}
      label={kind.label}
      inApp={kind.inBell ? channelState(kind, 'IN_APP') : undefined}
      email={channelState(kind, 'EMAIL')}
      onChange={(channel, on) => setOverride(kind, channel, on)}
      dataCyType={kind.group}
    />
  );

  return (
    <Dialog
      open
      onClose={onClose}
      maxWidth="sm"
      fullWidth
      data-cy="notifications-project-dialog"
    >
      {!isCustom && (
        <StyledInheritedBanner data-cy="notifications-project-dialog-inherited-banner">
          {t(
            'settings_notifications_project_dialog_inherited_banner',
            'Settings inherited from Global settings'
          )}
        </StyledInheritedBanner>
      )}
      <DialogTitle
        sx={{ display: 'flex', alignItems: 'center', gap: 2, pr: 5, pb: 0.5 }}
      >
        <Box flex={1}>
          <div>
            {t(
              'settings_notifications_project_dialog_title',
              'Project notifications'
            )}
          </div>
          <Box sx={{ fontSize: 14, fontWeight: 'normal' }}>
            {project.projectName}
          </Box>
        </Box>
        <Box
          sx={{
            width: 240,
            typography: 'body1',
            fontWeight: 'normal',
            '& .MuiFormControl-root, & .MuiInputBase-root': { width: '100%' },
          }}
        >
          <LanguagesSelect
            enableEmpty
            placeholder={t(
              'settings_notifications_languages_none',
              'No languages'
            )}
            allSelectedLabel={t('languages_permitted_list_select_all')}
            languages={project.availableLanguages}
            value={tags}
            onChange={setTags}
            context="notifications-project-languages-picker"
          />
        </Box>
      </DialogTitle>
      <DialogContent>
        <StyledDialogGrid>
          <EmailSentLabel>
            {t(
              'settings_notifications_email_sent_instantly',
              'Email sent instantly'
            )}
          </EmailSentLabel>
          <ChannelColumnHeaders />
          {kinds.filter((kind) => !kind.emailedInSummary).map(renderRow)}

          {workKinds.length > 0 && (
            <>
              <StyledSectionTitle gridColumn="1 / -1" pt={2}>
                {t('settings_notifications_group_my_work', 'Work for you')}
              </StyledSectionTitle>
              <EmailSentLabel>
                {t(
                  'settings_notifications_project_dialog_email_sent_with_frequency',
                  'Email sent: {frequency}',
                  { frequency: frequencyLabels[settings.summaryFrequency] }
                )}
              </EmailSentLabel>
              <ChannelColumnHeaders />
              {workKinds.map(renderRow)}
            </>
          )}
        </StyledDialogGrid>
      </DialogContent>
      <Box display="flex" justifyContent="space-between">
        <DialogActions>
          {!isGlobalProject(project) && (
            <Button
              variant="outlined"
              color="secondary"
              disabled={busy}
              onClick={resetToGlobal}
              data-cy="notifications-project-dialog-reset"
            >
              {t(
                'settings_notifications_project_dialog_reset',
                'Reset to Global'
              )}
            </Button>
          )}
        </DialogActions>
        <DialogActions>
          <Button onClick={onClose}>
            {t('settings_notifications_project_dialog_cancel', 'Cancel')}
          </Button>
          <Button
            variant="contained"
            color="primary"
            disabled={busy}
            onClick={save}
            data-cy="notifications-project-dialog-save"
          >
            {t('settings_notifications_project_dialog_save', 'Save')}
          </Button>
        </DialogActions>
      </Box>
    </Dialog>
  );
};
