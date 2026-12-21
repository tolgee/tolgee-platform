import { gcy } from '../../common/shared';

export class E2PasskeysReviewDialog {
  getRoot() {
    return gcy('passkeys-review-dialog');
  }

  getPasskeys() {
    return this.getRoot().findDcy('passkey-item');
  }

  getRenameButton() {
    return this.getRoot().findDcy('passkey-item-rename');
  }

  getEmptyMessage() {
    return this.getRoot().findDcy('passkeys-review-empty');
  }

  getLoadError() {
    return this.getRoot().findDcy('passkeys-review-error');
  }

  getConfirmButton() {
    return this.getRoot().findDcy('passkeys-review-confirm');
  }

  retry() {
    this.getRoot().findDcy('passkeys-review-retry').click();
  }

  deletePasskey() {
    this.getRoot().findDcy('passkey-item-delete').click();
    gcy('global-confirmation-confirm').click();
  }

  confirm() {
    this.getConfirmButton().click();
    this.assertClosed();
  }

  assertClosed() {
    this.getRoot().should('not.exist');
  }
}
