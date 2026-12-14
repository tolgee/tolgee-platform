import { useState } from 'react';
import { Box, IconButton, styled, Switch, Typography } from '@mui/material';
import { useTranslate } from '@tolgee/react';
import { Settings01 } from '@untitled-ui/icons-react';

import { useApiMutation } from 'tg.service/http/useQueryApi';
import {
  TABLE_FIRST_CELL,
  TABLE_LAST_CELL,
} from 'tg.component/languages/tableStyles';
import { Channel } from 'tg.views/userSettings/notifications/ChannelRow';
import { LanguageFlags } from 'tg.component/languages/LanguageFlags';
import { ProjectSettingsDialog } from 'tg.views/userSettings/notifications/ProjectSettingsDialog';
import {
  effectiveValue,
  isGlobalProject,
  ProjectSettings,
  selectedLanguages,
} from 'tg.views/userSettings/notifications/projectSettingsRules';
import { useNotificationKinds } from 'tg.views/userSettings/notifications/useNotificationKinds';
import {
  NOTIFICATION_SETTINGS_PREFIX,
  useNotificationSettings,
} from 'tg.views/userSettings/notifications/useNotificationSettings';

const StyledSummary = styled(Box)`
  display: flex;
  align-items: center;
  gap: ${({ theme }) => theme.spacing(0.75)};
  padding: ${({ theme }) => theme.spacing(0, 2)};
  font-size: 14px;
  color: ${({ theme }) => theme.palette.text.secondary};
`;

type Props = {
  project: ProjectSettings;
};

export const NotificationProjectRow = ({ project }: Props) => {
  const { t } = useTranslate();
  const kinds = useNotificationKinds();
  const [open, setOpen] = useState(false);
  const settings = useNotificationSettings().data;
  const muteMutation = useApiMutation({
    url: '/v2/notification-settings/projects/{projectId}',
    method: 'put',
    invalidatePrefix: NOTIFICATION_SETTINGS_PREFIX,
  });

  const toggleMute = async () => {
    await muteMutation.mutateAsync({
      path: { projectId: project.projectId },
      content: {
        'application/json': {
          muted: !project.muted,
          languageIds: project.languageIds,
          overrides: project.overrides,
        },
      },
    });
  };

  const summary = () => {
    if (!settings) {
      return null;
    }
    if (project.muted) {
      return t('settings_notifications_project_muted', 'Muted');
    }
    if (isGlobalProject(project)) {
      return t(
        'settings_notifications_project_inherited',
        'Inherited global settings'
      );
    }
    const count = (channel: Channel) =>
      kinds.filter(
        (kind) =>
          project.availableGroups.includes(kind.group) &&
          (channel === 'EMAIL' || kind.inBell) &&
          effectiveValue(kind, channel, settings, project.overrides ?? {})
      ).length;
    return t(
      'settings_notifications_project_counts',
      'In-App {inApp} · Email {email}',
      { inApp: count('IN_APP'), email: count('EMAIL') }
    );
  };

  return (
    <>
      <div className={TABLE_FIRST_CELL}>
        <Typography variant="body1">{project.projectName}</Typography>
      </div>
      <StyledSummary
        data-cy="notifications-project-languages"
        data-cy-project-id={project.projectId}
        sx={{ opacity: project.muted ? 0.4 : 1 }}
      >
        <LanguageFlags languages={selectedLanguages(project)} />
      </StyledSummary>
      <StyledSummary
        data-cy="notifications-project-summary"
        data-cy-project-id={project.projectId}
      >
        {summary()}
      </StyledSummary>
      <Box
        className={TABLE_LAST_CELL}
        display="flex"
        alignItems="center"
        gap={2}
      >
        <Box
          component="label"
          display="flex"
          alignItems="center"
          sx={{
            fontSize: 14,
            color: 'text.secondary',
            cursor: 'pointer',
            gap: 0.5,
          }}
        >
          <Switch
            size="small"
            checked={project.muted}
            disabled={muteMutation.isLoading}
            onChange={toggleMute}
            data-cy="notifications-project-mute-switch"
            data-cy-project-id={project.projectId}
          />
          {t('settings_notifications_project_mute_label', 'Mute')}
        </Box>
        <IconButton
          size="small"
          disabled={project.muted}
          onClick={() => setOpen(true)}
          data-cy="notifications-project-settings-button"
          data-cy-project-id={project.projectId}
        >
          <Settings01 />
        </IconButton>
      </Box>
      {open && (
        <ProjectSettingsDialog
          project={project}
          onClose={() => setOpen(false)}
        />
      )}
    </>
  );
};
