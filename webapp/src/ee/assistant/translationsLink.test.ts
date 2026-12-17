import { translationsLink } from 'tg.ee.module/assistant/translationsLink';

describe('translationsLink', () => {
  it('passes the search', () => {
    expect(translationsLink({ projectId: 5, search: 'good dog' })).toBe(
      '/projects/5/translations?search=good%20dog'
    );
  });

  it('passes search, languages and a filter in the view format', () => {
    const link = translationsLink({
      projectId: 5,
      search: 'dog',
      languages: ['en', 'de'],
      filterTag: ['draft'],
    });
    expect(link).toBe(
      '/projects/5/translations?search=dog&languages=en&languages=de&filters=' +
        encodeURIComponent('{"filterTag":["draft"]}')
    );
  });

  it('links to the plain view without arguments', () => {
    expect(translationsLink({ projectId: 5 })).toBe('/projects/5/translations');
  });
});
