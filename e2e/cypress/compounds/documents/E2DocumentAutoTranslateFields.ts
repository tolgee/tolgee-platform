import { gcy, gcyAdvanced } from '../../common/shared';

export class E2DocumentAutoTranslateFields {
  switchInput() {
    return gcy('document-auto-translate-switch').find('input');
  }

  languageInput(language: string) {
    return gcyAdvanced({
      value: 'document-auto-translate-language',
      language,
    }).find('input');
  }
}
