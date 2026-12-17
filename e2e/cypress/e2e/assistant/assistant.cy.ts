import { login } from '../../common/apiCalls/common';
import { projectSwitchingTestData } from '../../common/apiCalls/testData/testData';
import { HOST } from '../../common/constants';
import { waitForGlobalLoading } from '../../common/loading';
import { gcy } from '../../common/shared';

describe('Assistant', () => {
  beforeEach(() => {
    projectSwitchingTestData.clean();
    projectSwitchingTestData.generateStandard().then((res) => {
      const project = res.body.projects.find(
        (item) => item.name === 'Current project'
      );
      login('projectSwitchingUser', 'admin');
      cy.visit(`${HOST}/projects/${project.id}/translations`);
      waitForGlobalLoading();
    });
  });

  afterEach(() => {
    projectSwitchingTestData.clean();
  });

  it('answers a message and reopens the conversation from recent chats', () => {
    gcy('project-menu-item-assistant').click();
    gcy('assistant-input').type('Hello assistant');
    gcy('assistant-send').click();
    gcy('assistant-message-user').should('contain', 'Hello assistant');
    gcy('assistant-message-assistant').should(
      'contain',
      'Fake assistant response'
    );

    cy.reload();
    waitForGlobalLoading();
    gcy('assistant-recent-item').first().click();
    gcy('assistant-message-user').should('contain', 'Hello assistant');
    gcy('assistant-message-assistant').should(
      'contain',
      'Fake assistant response'
    );
  });
});
