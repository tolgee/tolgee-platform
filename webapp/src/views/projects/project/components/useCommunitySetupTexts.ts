import { useTranslate } from '@tolgee/react';

import { components } from 'tg.service/apiSchema.generated';

export type CommunitySetupStep =
  | 'description'
  | 'guidelines'
  | 'share'
  | 'inContext';

export const COMMUNITY_SETUP_STEPS: CommunitySetupStep[] = [
  'description',
  'guidelines',
  'share',
  'inContext',
];

type CommunityPageRequest = components['schemas']['CommunityPageRequest'];

export const isCommunityStepDone = (
  step: CommunitySetupStep,
  page: CommunityPageRequest
): boolean => {
  switch (step) {
    case 'description':
      return !!page.communityDescription;
    case 'guidelines':
      return !!page.communityGuidelines;
    case 'share':
      return page.communityShared;
    case 'inContext':
      return page.communityInContext;
  }
};

type StepTexts = {
  label: string;
  short: string;
  hint: string;
};

type TextFieldTexts = {
  fieldLabel: string;
  placeholder: string;
};

export const useCommunitySetupTexts = (): Record<
  CommunitySetupStep,
  StepTexts
> &
  Record<'descriptionField' | 'guidelinesField', TextFieldTexts> => {
  const { t } = useTranslate();

  return {
    descriptionField: {
      fieldLabel: t('community_settings_description_label'),
      placeholder: t('community_settings_description_placeholder'),
    },
    guidelinesField: {
      fieldLabel: t('community_settings_guidelines_label'),
      placeholder: t('community_guidelines_default'),
    },
    description: {
      label: t('community_settings_project_description'),
      short: t('community_settings_project_description_purpose'),
      hint: t('community_setup_hint_description'),
    },
    guidelines: {
      label: t('community_settings_guidelines_short'),
      short: t('community_settings_guidelines_purpose'),
      hint: t('community_setup_hint_guidelines'),
    },
    share: {
      label: t('community_settings_share'),
      short: t('community_settings_share_purpose'),
      hint: t('community_setup_hint_share'),
    },
    inContext: {
      label: t('community_settings_in_context'),
      short: t('community_settings_in_context_purpose'),
      hint: t('community_setup_hint_in_context'),
    },
  };
};
