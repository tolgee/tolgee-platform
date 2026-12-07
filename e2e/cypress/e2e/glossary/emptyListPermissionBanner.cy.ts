import {
  getProjectByNameFromTestData,
  glossaryTestData,
} from '../../common/apiCalls/testData/testData';
import { login } from '../../common/apiCalls/common';
import { gcy } from '../../common/shared';
import { TestDataStandardResponse } from '../../common/apiCalls/testData/generator';
import { E2TranslationsView } from '../../compounds/E2TranslationsView';
import { E2GlossariesView } from '../../compounds/glossaries/E2GlossariesView';

describe('Empty list permission banner', () => {
  let data: TestDataStandardResponse;

  beforeEach(() => {
    glossaryTestData.clean();
    glossaryTestData.generateStandard().then((res) => {
      data = res.body;
    });
  });

  afterEach(() => {
    glossaryTestData.clean();
  });

  it('is shown to a member on empty glossaries', () => {
    login('EmptyOrgMember');
    visitGlossaries();
    gcy('empty-list-permission-banner').should('be.visible');
    gcy('glossaries-empty-add-button').should('not.exist');
  });

  it('is not shown to the owner on empty glossaries', () => {
    login('Unaffiliated');
    visitGlossaries();
    gcy('glossaries-empty-add-button').should('be.visible');
    gcy('empty-list-permission-banner').should('not.exist');
  });

  it('is shown to a member on empty translations', () => {
    login('EmptyOrgMember');
    visitTranslations();
    gcy('empty-list-permission-banner').should('be.visible');
  });

  it('is not shown to the owner on empty translations', () => {
    login('Unaffiliated');
    visitTranslations();
    gcy('global-empty-state').should('be.visible');
    gcy('empty-list-permission-banner').should('not.exist');
  });

  it('is not shown to a member when the search finds nothing', () => {
    login('EmptyOrgMember');
    visitTranslations('nothing');
    gcy('global-empty-state').should('be.visible');
    gcy('empty-list-permission-banner').should('not.exist');
  });

  const visitGlossaries = () =>
    new E2GlossariesView().findAndVisit(data, 'Unaffiliated');

  const visitTranslations = (search?: string) => {
    const project = getProjectByNameFromTestData(data, 'TheEmptyProject');
    new E2TranslationsView().visit(project.id, { search });
  };
});
