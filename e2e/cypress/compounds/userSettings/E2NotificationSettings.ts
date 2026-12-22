import { HOST } from '../../common/constants';
import { waitForGlobalLoading } from '../../common/loading';
import { gcyAdvanced } from '../../common/shared';

type Channel = 'IN_APP' | 'EMAIL';
type ProjectElement =
  | 'notifications-project-settings-button'
  | 'notifications-project-mute-switch'
  | 'notifications-project-languages';

export class E2NotificationSettings {
  visit() {
    cy.visit(`${HOST}/account/notifications`);
    waitForGlobalLoading();
  }

  getToggle(type: string, channel: Channel) {
    return gcyAdvanced({
      value: 'notifications-settings-toggle',
      type,
      channel,
    });
  }

  getToggleInput(type: string, channel: Channel) {
    return this.getToggle(type, channel).find('input');
  }

  getDialogToggleInput(type: string, channel: Channel) {
    return cy
      .gcy('notifications-project-dialog')
      .findDcyAdvanced({
        value: 'notifications-settings-toggle',
        type,
        channel,
      })
      .find('input');
  }

  getProjectElement(value: ProjectElement, projectId: number) {
    return gcyAdvanced({ value, 'project-id': String(projectId) });
  }

  getProjectLanguages(projectId: number) {
    return this.getProjectElement(
      'notifications-project-languages',
      projectId
    ).findDcy('notifications-project-language');
  }

  getMuteSwitchInput(projectId: number) {
    return this.getProjectElement(
      'notifications-project-mute-switch',
      projectId
    ).find('input');
  }

  openProjectDialog(projectId: number) {
    this.getProjectElement(
      'notifications-project-settings-button',
      projectId
    ).click();
  }

  chooseOnlyGerman() {
    cy.gcy('translations-language-select-form-control').click();
    gcyAdvanced({
      value: 'translations-language-select-item',
      tag: 'fr',
    }).click();
    cy.get('body').type('{esc}');
  }

  getSummaryFrequencyInput() {
    return cy.gcy('notifications-summary-frequency').find('input');
  }

  chooseSummaryFrequency(option: string) {
    cy.gcy('notifications-summary-frequency').click();
    gcyAdvanced({
      value: 'notifications-summary-frequency-option',
      option,
    }).click();
  }
}
