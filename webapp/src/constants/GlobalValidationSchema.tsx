import { DefaultParamType, T, TFnType, TranslationKey } from '@tolgee/react';
import * as Yup from 'yup';
import {
  USAGE_CONTEXT_COMPONENT_MAX_LENGTH,
  USAGE_CONTEXT_DESCRIPTION_MAX_LENGTH,
  USAGE_CONTEXT_MAX_ITEMS,
} from 'tg.views/projects/translations/KeyEdit/usageContextLimits';

import { components } from 'tg.service/apiSchema.generated';
import { organizationService } from '../service/OrganizationService';
import { signUpService } from '../service/SignUpService';
import { checkParamNameIsValid } from '@tginternal/editor';
import { validateObject } from 'tg.fixtures/validateObject';

export type TranslateFunction = TFnType<
  DefaultParamType,
  string,
  TranslationKey
>;

type AccountType =
  components['schemas']['PrivateUserAccountModel']['accountType'];

export const PROJECT_DESCRIPTION_MAX_LENGTH = 2000;
export const COMMUNITY_TEXT_MAX_LENGTH = 10000;

Yup.setLocale({
  // use constant translation keys for messages without values
  mixed: {
    default: 'field_invalid',
    required: () => {
      return <T keyName="Validation - required field" />;
    },
  },
  string: {
    email: () => <T keyName="validation_email_is_not_valid" />,
    min: ({ min }) => (
      <T
        keyName="Field should have at least n chars"
        params={{ min: min.toString() }}
      />
    ),
    max: ({ max }) => (
      <T
        keyName="Field should have maximum of n chars"
        params={{ max: max.toString() }}
      />
    ),
  },
  number: {
    min: ({ min }) => (
      <T
        keyName="validation_schema_number_min_message"
        params={{ min: min.toString() }}
      />
    ),
    moreThan: ({ more }) => (
      <T
        keyName="validation_schema_number_more_than_message"
        defaultValue="Value must be greater than {value}"
        params={{ value: more.toString() }}
      />
    ),
  },
});

const isValidBranchName = (name: string | undefined): boolean => {
  if (!name) return false;

  // Allowed characters only: a-z, 0-9, . - _ / (lowercase)
  if (!/^[a-z0-9.\-_/]+$/.test(name)) return false;

  // Start: letter, number, or dot
  if (!/^[a-z0-9.]/.test(name)) return false;

  // End: letter, number, or dot
  if (!/[a-z0-9.]$/.test(name)) return false;

  // No consecutive slashes
  if (name.includes('//')) return false;

  // No consecutive dots
  if (name.includes('..')) return false;

  // Check slash-separated parts
  const parts = name.split('/');
  for (let i = 1; i < parts.length; i++) {
    // Parts after first slash cannot start with dot
    if (parts[i].startsWith('.')) return false;
  }

  // No part can end with .lock
  for (const part of parts) {
    if (part.endsWith('.lock')) return false;
  }

  return true;
};

const DEFAULT_TIER_SCHEMA = Yup.object({
  includedMtCredits: Yup.number().min(0),
  eurMonthly: Yup.number().min(0),
  eurYearly: Yup.number().min(0),
  usdMonthly: Yup.number().min(0),
  usdYearly: Yup.number().min(0),
  pricePerThousandKeys: Yup.number().min(0),
  pricePerSeat: Yup.number().min(0),
  pricePerThousandTranslations: Yup.number().min(0),
});

const wordTierSchema = (free: boolean) => {
  // The server requires the allowance on every word tier; only the EUR price is waived when free.
  if (free) {
    return Yup.object({
      includedWords: Yup.number().moreThan(0).required(),
      includedMtCredits: Yup.number().min(0),
      eurMonthly: Yup.number().min(0),
      eurYearly: Yup.number().min(0),
      usdMonthly: Yup.number().min(0),
      usdYearly: Yup.number().min(0),
    });
  }
  return Yup.object().shape(
    {
      includedWords: Yup.number().moreThan(0).required(),
      includedMtCredits: Yup.number().min(0),
      // Required from both sides so the message lands on a field the current mode actually renders.
      eurMonthly: Yup.number().when('eurYearly', {
        is: (eurYearly: any) => !(Number(eurYearly) > 0),
        then: Yup.number().moreThan(0).required(),
        otherwise: Yup.number().min(0),
      }),
      eurYearly: Yup.number().when('eurMonthly', {
        is: (eurMonthly: any) => !(Number(eurMonthly) > 0),
        then: Yup.number().moreThan(0).required(),
        otherwise: Yup.number().min(0),
      }),
      usdMonthly: Yup.number().min(0),
      usdYearly: Yup.number().min(0),
    },
    [['eurMonthly', 'eurYearly']]
  );
};

const tiersSchema = () =>
  Yup.array().when(['metricType', 'free'], {
    is: (metricType: any, free: any) => metricType === 'HOSTED_WORDS' && !free,
    then: Yup.array().of(wordTierSchema(false)),
    otherwise: Yup.array().when(['metricType', 'free'], {
      is: (metricType: any, free: any) =>
        metricType === 'HOSTED_WORDS' && Boolean(free),
      then: Yup.array().of(wordTierSchema(true)),
      otherwise: Yup.array().of(DEFAULT_TIER_SCHEMA),
    }),
  });

export class Validation {
  static readonly USER_PASSWORD = (t: TranslateFunction) =>
    Yup.string().min(8).max(50).required();

  static readonly RESET_PASSWORD_REQUEST = Yup.object().shape({
    email: Yup.string().email().required(),
  });

  private static readonly createEmailValidation = (): ((
    v
  ) => Promise<boolean>) =>
    debouncedValidation((v) => {
      try {
        Yup.string().required().email().validateSync(v);
        return true;
      } catch (e) {
        return false;
      }
    }, signUpService.validateEmail);

  static readonly SIGN_UP = (t: TranslateFunction, orgRequired: boolean) =>
    Yup.object().shape({
      password: Validation.USER_PASSWORD(t),
      name: Yup.string().required(),
      email: Yup.string()
        .email()
        .required()
        .test(
          'checkEmailUnique',
          t('validation_email_not_unique'),
          Validation.createEmailValidation()
        ),
      organizationName: orgRequired
        ? Yup.string().min(3).max(50).required()
        : Yup.string(),
    });

  static readonly USER_SETTINGS = (
    accountType: AccountType,
    currentEmail: string
  ) =>
    Yup.object().shape({
      currentPassword: Yup.string().when('email', {
        is: (email) => email !== currentEmail,
        then: Yup.string().required('Current password is required'),
      }),
      name: Yup.string().required(),
      email:
        accountType === 'MANAGED'
          ? Yup.string()
          : Yup.string().email().required(),
    });

  static readonly USER_PASSWORD_CHANGE = (t: TranslateFunction) =>
    Yup.object().shape({
      currentPassword: Yup.string().required(),
      password: Validation.USER_PASSWORD(t),
    });

  static readonly PASSWORD_RESET = (t: TranslateFunction) =>
    Yup.object().shape({
      password: Validation.USER_PASSWORD(t),
    });

  static readonly USER_MFA_ENABLE = Yup.object().shape({
    password: Yup.string().required(),
    otp: Yup.string().required().min(6).max(6),
  });

  static readonly USER_MFA_VIEW_RECOVERY = Yup.object().shape({
    password: Yup.string().required(),
  });

  static readonly USER_MFA_DISABLE = Yup.object().shape({
    password: Yup.string().required(),
  });

  static readonly PASSKEY_RENAME = Yup.object().shape({
    name: Yup.string().trim().required().max(100),
  });

  static readonly API_KEY_SCOPES = Yup.mixed().test(
    'is-set',
    'Set at least one scope',
    (v) => !!(v as Set<string>).size
  );

  static readonly EDIT_API_KEY = Yup.object().shape({
    scopes: Validation.API_KEY_SCOPES,
    description: Yup.string().required().min(1).max(250),
  });

  static readonly REGENERATE_API_KEY = Yup.object().shape({
    expiresAt: Yup.number().min(new Date().getTime()).nullable(true),
  });

  static readonly CREATE_API_KEY = Yup.object().shape({
    projectId: Yup.number().required(),
    scopes: Yup.mixed().test(
      'is-set',
      'Set at least one scope',
      (v) => !!(v as Set<string>).size
    ),
    description: Yup.string().required().min(1).max(250),
    expiresAt: Yup.number().min(new Date().getTime()).nullable(true),
  });

  static readonly CREATE_PAT = Yup.object().shape({
    description: Yup.string().required().min(1).max(250),
    expiresAt: Yup.number().min(new Date().getTime()).nullable(true),
  });

  static readonly TRANSLATION_KEY = Yup.string().required();

  static readonly TRANSLATION_TRANSLATION = Yup.string();

  static readonly LANGUAGE_NAME = Yup.string().required().max(100);
  static readonly LANGUAGE_TAG = (
    t: TranslateFunction,
    existingTags?: string[]
  ) =>
    Yup.string()
      .required()
      .max(20)
      .test({
        name: 'language-tag-exists',
        test: (value) => !existingTags?.includes(value!),
        message: t('validation_language_tag_exists'),
      })
      .matches(/^[^,]*$/, {
        message: t('validation_cannot_contain_coma'),
      });
  static readonly LANGUAGE_ORIGINAL_NAME = Yup.string().required().max(100);
  static readonly LANGUAGE_FLAG_EMOJI = Yup.string().required().max(20);

  static readonly LANGUAGE = (t: TranslateFunction, existingTags?: string[]) =>
    Yup.object().shape({
      name: Validation.LANGUAGE_NAME,
      originalName: Validation.LANGUAGE_ORIGINAL_NAME,
      tag: Validation.LANGUAGE_TAG(t, existingTags),
      flagEmoji: Validation.LANGUAGE_FLAG_EMOJI,
    });

  static readonly KEY_TRANSLATION_CREATION = (langs: string[]) => {
    const translationValidation = langs.reduce(
      (validation, lang) => ({
        ...validation,
        ['translations.' + lang]: Validation.TRANSLATION_TRANSLATION,
      }),
      {}
    );
    return Yup.object().shape({
      key: Validation.TRANSLATION_KEY,
      ...translationValidation,
    });
  };

  static readonly PROJECT_CREATION = (t: (string) => string) =>
    Yup.object().shape({
      name: Yup.string().trim().required().min(3).max(50),
      languages: Yup.array()
        .required()
        .min(1, t('project_creation_add_at_least_one_language'))
        .of(Validation.LANGUAGE(t, []).nullable())
        .test(
          'language-repeated',
          t('create_project_validation_language_repeated'),
          (values) =>
            new Set(values?.map((i) => i?.name)).size ==
              (values?.length || 0) &&
            new Set(values?.map((i) => i?.tag)).size == (values?.length || 0)
        ),
      baseLanguageTag: Yup.string().required(),
    });

  static readonly PROJECT_SETTINGS = Yup.object().shape({
    name: Yup.string().trim().required().min(3).max(100),
    description: Yup.string()
      .nullable()
      .min(3)
      .max(PROJECT_DESCRIPTION_MAX_LENGTH),
  });

  static readonly TRANSLATION_MEMORY_CREATE_EDIT = Yup.object().shape({
    name: Yup.string().required().min(1).max(100),
    baseLanguage: Yup.object()
      .required()
      .shape({
        tag: Yup.string().min(1).required(),
      }),
    defaultPenalty: Yup.number()
      .transform((value, originalValue) =>
        originalValue === '' || originalValue === null ? 0 : value
      )
      .typeError(() => (
        <T
          keyName="validation_must_be_whole_number"
          defaultValue="Must be a whole number between 0 and 100"
        />
      ))
      .integer(() => (
        <T
          keyName="validation_must_be_whole_number"
          defaultValue="Must be a whole number between 0 and 100"
        />
      ))
      .min(0)
      .max(100)
      .required(),
    writeOnlyReviewed: Yup.boolean().required(),
  });

  private static slugValidation(min: number, max: number) {
    return Yup.string()
      .min(min)
      .max(max)
      .matches(/^[a-z0-9-]*[a-z]+[a-z0-9-]*$/, {
        message: (
          <T keyName="slug_validation_can_contain_just_lowercase_numbers_hyphens" />
        ),
      });
  }

  static readonly ORGANIZATION_CREATE_OR_EDIT = (
    t: TranslateFunction,
    slugInitialValue?: string
  ) => {
    const slugSyncValidation = Validation.slugValidation(3, 60).required();

    const slugUniqueDebouncedAsyncValidation = (v) => {
      if (slugInitialValue === v) {
        return true;
      }
      return debouncedValidation(
        (v) => {
          try {
            slugSyncValidation.validateSync(v);
            return true;
          } catch (e) {
            return false;
          }
        },
        (v) => organizationService.validateSlug(v)
      )(v);
    };
    return Yup.object().shape({
      name: Yup.string().required().min(3).max(50),
      slug: slugSyncValidation.test(
        'slugUnique',
        t('validation_slug_not_unique'),
        slugUniqueDebouncedAsyncValidation
      ),
      description: Yup.string().nullable(),
    });
  };

  static readonly INVITE_DIALOG_PROJECT = (t: TranslateFunction) =>
    Yup.object({
      permission: Yup.string(),
      permissionLanguages: Yup.array(Yup.string()),
      type: Yup.string(),
      text: Yup.string().when('type', (val: string) =>
        val === 'email'
          ? Yup.string()
              .email(t('validation_email_is_not_valid'))
              .required(t('Validation - required field'))
          : val === 'link'
          ? Yup.string().required(t('Validation - required field'))
          : Yup.string()
      ),
      agency: Yup.number().when('type', (val: string) =>
        val === 'agency' ? Yup.string().required() : Yup.string()
      ),
    });

  static readonly INVITE_DIALOG_ORGANIZATION = (t: TranslateFunction) =>
    Yup.object({
      permission: Yup.string(),
      type: Yup.string(),
      text: Yup.string().when('type', (val: string) =>
        val === 'email'
          ? Yup.string()
              .email(t('validation_email_is_not_valid'))
              .required(t('Validation - required field'))
          : Yup.string().required(t('Validation - required field'))
      ),
    });

  static readonly BILLING_RECIPIENT_EMAIL = Yup.object({
    emailRecipient: Yup.string().required().email(),
  });

  static readonly NAMESPACE_FORM = Yup.object({
    namespace: Yup.string().required().max(100),
  });

  static readonly EE_LICENSE_FORM = Yup.object({
    licenseKey: Yup.string().required().max(100),
  });

  static readonly CLOUD_PLAN_FORM = Yup.object({
    name: Yup.string().required(),
    type: Yup.string().required(),
    stripeProductId: Yup.string().when(['free', 'newStripeProduct'], {
      is: (free: any, newStripeProduct: any) => !free && !newStripeProduct,
      then: Yup.string().required(),
    }),
    tiers: tiersSchema(),
    mtOverageEur: Yup.number().min(0),
    mtOverageUsd: Yup.number().min(0),
    free: Yup.boolean(),
    stripeProductName: Yup.string().when(['free', 'newStripeProduct'], {
      is: (free: any, newStripeProduct: any) => !free && newStripeProduct,
      then: Yup.string().required(),
    }),
  });

  static readonly EE_PLAN_FORM = Yup.object({
    name: Yup.string().required(),
    stripeProductId: Yup.string().when('free', {
      is: false,
      then: Yup.string().required(),
    }),
    tiers: tiersSchema(),
  });

  static readonly STORAGE_FORM_AZURE_CREATE = Yup.object({
    name: Yup.string().required().max(100),
    publicUrlPrefix: Yup.string().required().max(255),
    azureContentStorageConfig: Yup.object({
      connectionString: Yup.string().required().max(255),
      containerName: Yup.string().required().max(255),
    }),
  });

  static readonly STORAGE_FORM_AZURE_UPDATE = Yup.object().shape({
    name: Yup.string().required().max(100),
    publicUrlPrefix: Yup.string().required().max(255),
    azureContentStorageConfig: Yup.object({
      containerName: Yup.string().required().max(255),
    }),
  });

  static readonly STORAGE_FORM_S3_CREATE = Yup.object().shape({
    name: Yup.string().required().max(100),
    publicUrlPrefix: Yup.string().required().max(255),
    s3ContentStorageConfig: Yup.object({
      bucketName: Yup.string().required().max(255),
      accessKey: Yup.string().required().max(255),
      secretKey: Yup.string().required().max(255),
      endpoint: Yup.string().required().max(255),
      signingRegion: Yup.string().required().max(255),
    }),
  });

  static readonly STORAGE_FORM_S3_UPDATE = Yup.object().shape({
    name: Yup.string().required().max(100),
    publicUrlPrefix: Yup.string().required().max(255),
    s3ContentStorageConfig: Yup.object({
      bucketName: Yup.string().required().max(255),
      endpoint: Yup.string().required().max(255),
      signingRegion: Yup.string().required().max(255),
    }),
  });

  static readonly CONTENT_DELIVERY_FORM = Yup.object().shape({
    name: Yup.string().required().max(100),
    languages: Yup.array().min(1),
    states: Yup.array().min(1),
    slug: Yup.string().when('contentStorageId', {
      is(value?: number) {
        return !!value;
      },
      then: Validation.slugValidation(1, 60),
    }),
  });

  static readonly WEBHOOK_FORM = Yup.object().shape({
    url: Yup.string().required().max(255),
  });

  static readonly GIT_CONNECT_FORM = (t: TranslateFunction) =>
    Yup.object().shape({
      repositoryId: Yup.number().required(),
      gitBranch: Yup.string().required().max(255),
      fileStructureTemplate: Yup.string()
        .required(
          t(
            'git_connect_path_empty',
            'Enter the path to the translation files.'
          )
        )
        .max(255)
        .test(
          'git-path-language',
          t(
            'git_connect_path_needs_language',
            'The path needs {placeholder} where the language goes.',
            { placeholder: '{languageTag}' }
          ),
          (value) => !!value && value.includes('{languageTag}')
        )
        .test(
          'git-path-inside',
          t(
            'git_connect_path_outside',
            'The path must stay inside the repository.'
          ),
          (value) =>
            !!value &&
            !value.startsWith('/') &&
            !value.includes('\\') &&
            !value.split('/').includes('..')
        ),
      commitMessage: Yup.string().required().max(200),
    });

  static readonly NEW_KEY_FORM = (t: TranslateFunction) =>
    Yup.object().shape({
      name: Yup.string().required(),
      pluralParameter: Yup.string().when('isPlural', {
        is: true,
        then: Yup.string().test(
          'invalid-plural-parameter',
          t('validation_invalid_plural_parameter'),
          (value) => checkParamNameIsValid(value ?? '')
        ),
      }),
      maxCharLimit: Yup.mixed().test(
        'positive-integer',
        t('validation_positive_integer_required'),
        (value) => value === undefined || (Number.isInteger(value) && value > 0)
      ),
    });

  static readonly KEY_SETTINGS_FORM = (t: TranslateFunction) =>
    Yup.object().shape({
      usageContext: Yup.array()
        .max(USAGE_CONTEXT_MAX_ITEMS)
        .of(
          Yup.object().shape({
            component: Yup.string()
              .trim()
              .max(USAGE_CONTEXT_COMPONENT_MAX_LENGTH)
              .when('description', {
                is: (description?: string) => Boolean(description?.trim()),
                then: (schema) => schema.required(),
              }),
            description: Yup.string().max(USAGE_CONTEXT_DESCRIPTION_MAX_LENGTH),
          })
        ),
      custom: Yup.string().test(
        'invalid-custom-values',
        t('validation_invalid_custom_values'),
        validateObject
      ),
      maxCharLimit: Yup.mixed().test(
        'positive-integer',
        t('validation_positive_integer_required'),
        (value) => value === undefined || (Number.isInteger(value) && value > 0)
      ),
    });

  static readonly CREATE_TASK_FORM = (t: TranslateFunction) =>
    Yup.object().shape({
      name: Yup.string().min(3).optional(),
      languages: Yup.array(Yup.number()).min(
        1,
        t('validation_no_language_selected')
      ),
    });

  static readonly UPDATE_TASK_FORM = (t: TranslateFunction) =>
    Yup.object().shape({
      name: Yup.string().min(3).optional(),
    });

  private static readonly validateUrlWithPort = (
    value: string | undefined
  ): boolean => {
    if (!value) return false;
    const urlPattern = /^(http|https):\/\/[\w.-]+(:\d+)?(\/[^\s]*)?$/;
    return urlPattern.test(value);
  };

  static readonly SSO_PROVIDER_ENABLED = (t: TranslateFunction) =>
    Yup.object().shape({
      force: Yup.boolean().required(),
      clientId: Yup.string().required().max(255),
      domain: Yup.string().required().max(255),
      clientSecret: Yup.string().required().max(255),
      authorizationUri: Yup.string()
        .required()
        .max(255)
        .test(
          'is-valid-url-with-port',
          t('sso_invalid_url_format'),
          Validation.validateUrlWithPort
        ),
      tokenUri: Yup.string()
        .required()
        .max(255)
        .test(
          'is-valid-url-with-port',
          t('sso_invalid_url_format'),
          Validation.validateUrlWithPort
        ),
    });

  static readonly SSO_PROVIDER_DISABLED = (t: TranslateFunction) =>
    Yup.object().shape({
      force: Yup.boolean().required(),
      clientId: Yup.string().max(255),
      domain: Yup.string().max(255),
      clientSecret: Yup.string().max(255),
      authorizationUri: Yup.string().max(255),
      tokenUri: Yup.string().max(255),
    });

  static readonly TRANSLATION_AGENCY_FORM = () =>
    Yup.object().shape({
      name: Yup.string().min(3).required(),
      email: Yup.string().min(3).required(),
    });

  static readonly PROMPT_RENAME = () =>
    Yup.object().shape({
      name: Yup.string().required(),
    });

  static readonly PROMPT_SAVE_AS = () =>
    Yup.object().shape({
      name: Yup.string().required(),
    });

  static readonly GLOSSARY_CREATE_FORM = (t: TranslateFunction) =>
    Yup.object().shape({
      name: Yup.string().min(3).required(),
      baseLanguage: Yup.object()
        .required()
        .shape({
          tag: Yup.string().min(1).required(),
        }),
      assignedProjects: Yup.array().of(
        Yup.object().shape({
          id: Yup.number().required(),
        })
      ),
    });

  static readonly GLOSSARY_TERM_CREATE_FORM = (t: TranslateFunction) =>
    Yup.object().shape({
      text: Yup.string().required(),
      description: Yup.string().optional().nullable(),
      nonTranslatable: Yup.boolean(),
      caseSensitive: Yup.boolean(),
      abbreviation: Yup.boolean(),
      forbidden: Yup.boolean(),
    });

  static readonly TRANSLATION_LABEL = (t: TranslateFunction) =>
    Yup.object().shape({
      name: Yup.string().required().min(3).max(100),
      description: Yup.string().nullable().min(3).max(2000),
      color: Yup.string()
        .required()
        .matches(/^#[0-9A-F]{6}$/i, t('validation_invalid_hex_color')),
    });

  static readonly BRANCH = (t: TranslateFunction) =>
    Yup.object().shape({
      name: Yup.string()
        .required()
        .min(2)
        .max(100)
        .test(
          'valid-branch-name',
          t('validation_invalid_branch_name'),
          (value) => isValidBranchName(value)
        ),
    });

  static readonly BRANCH_MERGE = (t: TranslateFunction) => Yup.object({});

  static readonly PLAN_MIGRATION_FORM = () =>
    Yup.object().shape({
      monthlyOffsetDays: Yup.number().required().min(0),
      yearlyOffsetDays: Yup.number().required().min(0),
      customEmailBody: Yup.string().nullable(),
    });
}

let GLOBAL_VALIDATION_DEBOUNCE_TIMER: any = undefined;

/**
 * @param syncValidationCallback sync validation callback - must return true to async validation be called
 * @param asyncValidationCallback the async validation
 * @return Promise<true> if valid
 */
const debouncedValidation = (
  syncValidationCallback: (v) => boolean,
  asyncValidationCallback: (v) => Promise<boolean>
): ((v) => Promise<boolean>) => {
  let lastValue = undefined as any;
  let lastResult = undefined as any;
  return (v) => {
    clearTimeout(GLOBAL_VALIDATION_DEBOUNCE_TIMER);
    return new Promise((resolve) => {
      GLOBAL_VALIDATION_DEBOUNCE_TIMER = setTimeout(() => {
        if (lastValue == v) {
          resolve(lastResult);
          return;
        }
        lastResult = syncValidationCallback(v) && asyncValidationCallback(v);
        resolve(lastResult);
        lastValue = v;
      }, 500);
    });
  };
};
