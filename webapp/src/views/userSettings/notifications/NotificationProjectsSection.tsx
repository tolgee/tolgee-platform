import { Box } from '@mui/material';
import { Fragment } from 'react';

import {
  StyledLanguageTable,
  TABLE_DIVIDER,
} from 'tg.component/languages/tableStyles';
import { NotificationProjectRow } from 'tg.views/userSettings/notifications/NotificationProjectRow';
import { ProjectSettings } from 'tg.views/userSettings/notifications/projectSettingsRules';

type Props = {
  projects: ProjectSettings[];
};

export const NotificationProjectsSection = ({ projects }: Props) => (
  <Box gridColumn="1 / -1" data-cy="notifications-projects-table">
    <StyledLanguageTable style={{ gridTemplateColumns: '1fr 1fr 1fr auto' }}>
      {projects.map((project, i) => (
        <Fragment key={project.projectId}>
          {i > 0 && <div className={TABLE_DIVIDER} />}
          <NotificationProjectRow project={project} />
        </Fragment>
      ))}
    </StyledLanguageTable>
  </Box>
);
