import { gcy, gcyAdvanced } from '../../common/shared';

export class E2GitPreviewDialog {
  shouldTarget(target: string) {
    gcy('git-preview-target').should('have.text', target);
    return this;
  }

  shouldHaveFile(path: string) {
    gcyAdvanced({ value: 'git-preview-file', path }).should('be.visible');
    return this;
  }

  shouldHaveFiles(count: number) {
    gcy('git-preview-file').should('have.length', count);
    return this;
  }

  shouldSayOnlyExistingKeys() {
    gcy('git-preview-existing-keys').should('be.visible');
    return this;
  }

  push() {
    gcy('git-preview-push-button').click();
    gcy('git-preview-dialog').should('not.exist');
  }
}
