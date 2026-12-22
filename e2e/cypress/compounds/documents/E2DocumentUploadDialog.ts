import 'cypress-file-upload';
import { gcy } from '../../common/shared';
import { E2DocumentAutoTranslateFields } from './E2DocumentAutoTranslateFields';

export class E2DocumentUploadDialog {
  autoTranslate = new E2DocumentAutoTranslateFields();

  open() {
    gcy('global-plus-button').click();
  }

  attachFile(fixturePath: string) {
    gcy('document-upload-dialog')
      .find('input[type="file"]')
      .attachFile(fixturePath, { subjectType: 'input' });
  }

  openAutoTranslateSection() {
    gcy('document-upload-auto-translate-summary').click();
  }

  autoTranslateSection() {
    return gcy('document-upload-auto-translate');
  }

  skippedAutoTranslationWarning() {
    return gcy('document-upload-auto-translate-skipped');
  }

  submit() {
    gcy('document-upload-submit').click();
  }
}
