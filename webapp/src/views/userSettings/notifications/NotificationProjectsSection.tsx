import { Box } from '@mui/material';

import { StyledLanguageTable } from 'tg.component/languages/tableStyles';
import { NotificationProjectRow } from 'tg.views/userSettings/notifications/NotificationProjectRow';
import { ProjectSettings } from 'tg.views/userSettings/notifications/projectSettingsRules';

type Props = {
  projects: ProjectSettings[];
};

export const NotificationProjectsSection = ({ projects }: Props) => (
  <Box gridColumn="1 / -1" data-cy="notifications-projects-table">
    <StyledLanguageTable style={{ gridTemplateColumns: '1fr 1fr 1fr auto' }}>
      {projects.map((project) => (
        <NotificationProjectRow key={project.projectId} project={project} />
      ))}
    </StyledLanguageTable>
  </Box>
);
