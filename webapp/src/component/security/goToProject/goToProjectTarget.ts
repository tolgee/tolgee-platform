import { LINKS, PARAMS } from 'tg.constants/links';

const SECTION_SEGMENT = /^[A-Za-z0-9_-]+$/;

const SECTION_PARAM = 'path';

export function projectSection(raw: string | null): string | undefined {
  if (!raw) {
    return undefined;
  }
  const segments = raw.replace(/^\/+|\/+$/g, '').split('/');
  if (!segments.every((segment) => SECTION_SEGMENT.test(segment))) {
    return undefined;
  }
  return segments.join('/');
}

export function goToProjectTarget(projectId: number, search: string): string {
  const params = new URLSearchParams(search);
  const section = projectSection(params.get(SECTION_PARAM));
  params.delete(SECTION_PARAM);

  const projectPath = LINKS.PROJECT.build({
    [PARAMS.PROJECT_ID]: projectId,
  });
  const path = section ? `${projectPath}/${section}` : projectPath;
  const query = params.toString();
  return query ? `${path}?${query}` : path;
}
