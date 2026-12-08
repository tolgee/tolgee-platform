import { gcyAdvanced } from '../../common/shared';

export class E2NotificationsPopup {
  open() {
    cy.gcy('notifications-button').click();
  }

  getWorkItem(type: string) {
    return gcyAdvanced({ value: 'notifications-work-item', type });
  }

  getCommentItem() {
    return cy.gcy('notifications-comment-item');
  }
}
