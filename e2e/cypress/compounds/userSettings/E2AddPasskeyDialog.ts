import { gcy, gcyAdvanced } from '../../common/shared';

export class E2AddPasskeyDialog {
  open() {
    gcy('passkey-add-button').click();
    this.getStep('confirm').should('be.visible');
  }

  getRoot() {
    return gcy('passkey-add-dialog');
  }

  getStep(step: 'confirm' | 'create') {
    return gcyAdvanced({ value: 'passkey-add-dialog', step });
  }

  getPasswordInput() {
    return this.getRoot().findDcy('sensitive-dialog-password-input');
  }

  getOtpInput() {
    return this.getRoot().findDcy('sensitive-dialog-otp-input');
  }

  getOtpHint() {
    return this.getRoot().findDcy('passkey-add-otp-hint');
  }

  getPasskeyButton() {
    return this.getRoot().findDcy('sensitive-dialog-passkey-button');
  }

  getUsePasskeyLink() {
    return this.getRoot().findDcy('sensitive-dialog-use-passkey');
  }

  getConfirmError(code?: string) {
    if (code === undefined) {
      return this.getRoot().findDcy('error-message');
    }
    return this.getRoot().findDcyAdvanced({ value: 'error-message', code });
  }

  getConfirmedMessage() {
    return this.getRoot().findDcy('passkey-add-confirmed');
  }

  getCreateButton() {
    return this.getRoot().findDcy('passkey-add-create-button');
  }

  getCreateError() {
    return this.getRoot().findDcy('passkey-add-error');
  }

  confirmWithPassword(password: string, otp?: string) {
    this.getPasswordInput().clear().type(password);
    if (otp !== undefined) {
      this.getOtpInput().clear().type(otp);
    }
    this.getRoot().findDcy('global-form-save-button').click();
  }

  create() {
    this.getStep('create').should('be.visible');
    this.getCreateButton().click();
    this.assertClosed();
  }

  cancel() {
    this.getRoot().findDcy('global-form-cancel-button').click();
    this.assertClosed();
  }

  startCreating() {
    this.getStep('create').should('be.visible');
    this.getCreateButton().click();
    this.getCreateButton().should('be.disabled');
  }

  clickOutside() {
    this.getRoot().click('topLeft');
    this.assertClosed();
  }

  pressEscape() {
    this.getRoot().type('{esc}');
    this.assertClosed();
  }

  assertClosed() {
    this.getRoot().should('not.exist');
  }
}
