import { describe, expect, it } from 'vitest';
import { Validation } from 'tg.constants/GlobalValidationSchema';

describe('SSO provider client secret', () => {
  const t = ((key: string) => key) as any;
  const storedTokenUri = 'https://idp.example.com/token';
  const keepsStoredSecret = (tokenUri: string | undefined) =>
    tokenUri === storedTokenUri;
  const schema = Validation.SSO_PROVIDER_ENABLED(t, keepsStoredSecret);
  const values = (overrides: Record<string, unknown>) => ({
    force: false,
    clientId: 'client',
    domain: 'example.com',
    clientSecret: '',
    authorizationUri: 'https://idp.example.com/authorize',
    tokenUri: storedTokenUri,
    ...overrides,
  });

  it('accepts an empty secret while the stored one is kept', async () => {
    await expect(schema.validate(values({}))).resolves.toBeTruthy();
  });

  it('requires the secret once the token uri changes', async () => {
    await expect(
      schema.validateAt(
        'clientSecret',
        values({ tokenUri: 'https://other.example.com/token' })
      )
    ).rejects.toThrow();
  });
});
