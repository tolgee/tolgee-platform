import { describe, expect, it } from 'vitest';
import { getSpendingLimitPopoverVariant } from './spendingLimitPopoverVariant';

describe('spending limit popover', () => {
  const mtCreditsLimitOnCloud = {
    billingEnabled: true,
    errorCode: 'credit_spending_limit_exceeded',
  };

  it('lets an owner change the MT credits limit', () => {
    expect(
      getSpendingLimitPopoverVariant({
        ...mtCreditsLimitOnCloud,
        organizationRole: 'OWNER',
      })
    ).toBe('changeLimit');
  });

  it.each(['MEMBER', 'MAINTAINER', undefined])(
    'sends a user with the role %s to an organization owner',
    (organizationRole) => {
      expect(
        getSpendingLimitPopoverVariant({
          ...mtCreditsLimitOnCloud,
          organizationRole,
        })
      ).toBe('askOwner');
    }
  );

  it.each([
    'seats_spending_limit_exceeded',
    'keys_spending_limit_exceeded',
    'translation_spending_limit_exceeded',
    'words_spending_limit_exceeded',
    undefined,
  ])('keeps the support text for %s, even for an owner', (errorCode) => {
    expect(
      getSpendingLimitPopoverVariant({
        billingEnabled: true,
        organizationRole: 'OWNER',
        errorCode,
      })
    ).toBe('contactSupport');
  });

  it('keeps the support text where billing is not available', () => {
    expect(
      getSpendingLimitPopoverVariant({
        billingEnabled: false,
        organizationRole: 'OWNER',
        errorCode: 'credit_spending_limit_exceeded',
      })
    ).toBe('contactSupport');
  });
});
