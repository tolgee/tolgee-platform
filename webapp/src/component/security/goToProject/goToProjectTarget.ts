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

function withForwardedParams(path: string, search: string): string {
  const params = new URLSearchParams(search);
  params.delete(SECTION_PARAM);
  const query = params.toString();
  return query ? `${path}?${query}` : path;
}

export function goToProjectTarget(projectId: number, search: string): string {
  const section = projectSection(
    new URLSearchParams(search).get(SECTION_PARAM)
  );
  const projectPath = LINKS.PROJECT.build({
    [PARAMS.PROJECT_ID]: projectId,
  });
  const path = section ? `${projectPath}/${section}` : projectPath;
  return withForwardedParams(path, search);
}

export function createProjectTarget(search: string): string {
  return withForwardedParams(LINKS.PROJECT_ADD.build(), search);
}
