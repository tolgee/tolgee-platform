import { useProject } from 'tg.hooks/useProject';
import { ProjectLanguagesProvider } from 'tg.hooks/ProjectLanguagesProvider';
import { DocumentSettingsFields } from 'tg.ee.module/documents/DocumentSettingsFields';

export const DocumentSettings = () => {
  const project = useProject();
  if (project.type !== 'DOCUMENTS') {
    return null;
  }
  return (
    <ProjectLanguagesProvider>
      <DocumentSettingsFields />
    </ProjectLanguagesProvider>
  );
};
