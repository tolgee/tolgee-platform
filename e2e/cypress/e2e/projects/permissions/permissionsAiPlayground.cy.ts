import { HOST } from '../../../common/constants';
import { setFeature } from '../../../common/features';
import {
  checkPermissions,
  RUN,
  SKIP,
  visitProjectWithPermissions,
} from '../../../common/permissions/main';
import { gcy } from '../../../common/shared';

describe('Permissions AI playground', () => {
  it('prompts.view', () => {
    visitProjectWithPermissions({ scopes: ['prompts.view'] }).then(
      (projectInfo) => {
        checkPermissions(projectInfo, {
          'project-menu-item-dashboard': SKIP,
          'project-menu-item-ai': RUN,
        });
      }
    );
  });

  it('prompts.edit', () => {
    visitProjectWithPermissions({ scopes: ['prompts.edit'] }).then(
      (projectInfo) => {
        checkPermissions(projectInfo, {
          'project-menu-item-dashboard': SKIP,
          'project-menu-item-translations': RUN,
          'project-menu-item-export': RUN,
          'project-menu-item-integrate': RUN,
          'project-menu-item-ai': RUN,
        });
      }
    );
  });

  it('prompts.edit is redirected from language editing pages to the languages list', () => {
    visitProjectWithPermissions({ scopes: ['prompts.edit'] }).then(
      ({ project }) => {
        const languagesPath = `/projects/${project.id}/languages`;
        [
          `${languagesPath}/mt`,
          `${languagesPath}/language/${project.baseLanguage.id}`,
        ].forEach((path) => {
          cy.visit(`${HOST}${path}`);
          cy.location('pathname').should('eq', languagesPath);
          gcy('languages-menu-project-languages').should('be.visible');
          gcy('languages-menu-machine-translation').should('not.exist');
          gcy('language-modify-form').should('not.exist');
        });
      }
    );
  });

  it('prompts.edit sees the QA toggle disabled', () => {
    setFeature('QA_CHECKS', true);
    visitProjectWithPermissions({ scopes: ['prompts.edit'] }).then(
      ({ project }) => {
        cy.visit(`${HOST}/projects/${project.id}/manage/edit/qa`);
        gcy('qa-enabled-toggle').find('input').should('be.disabled');
      }
    );
  });
});
