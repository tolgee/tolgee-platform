import { DialogContent, FormControlLabel } from '@mui/material';
import { useTranslate } from '@tolgee/react';
import { Form, Formik, setNestedObjectValues } from 'formik';
import * as Yup from 'yup';

import { TextField } from 'tg.component/common/form/fields/TextField';
import { Checkbox } from 'tg.component/common/form/fields/Checkbox';
import { components } from 'tg.service/apiSchema.generated';
import { Validation } from 'tg.constants/GlobalValidationSchema';
import { LabelHint } from 'tg.component/common/LabelHint';
import { StorageFormActions } from './StorageFormActions';

type ContentStorageRequest = components['schemas']['ContentStorageRequest'];
type ContentStorageModel = components['schemas']['ContentStorageModel'];

type FormResult = {
  name: string;
  publicUrlPrefix: string;
  s3ContentStorageConfig: ContentStorageRequest['s3ContentStorageConfig'];
};

type Props = {
  onSubmit: (values: FormResult) => void;
  isSubmitting: boolean;
  onTest: (values: FormResult) => void;
  isTesting: boolean;
  onDelete?: () => void;
  isDeleting?: boolean;
  onClose: () => void;
  data?: ContentStorageModel;
};

const TARGET_FIELDS = ['endpoint', 'bucketName', 'signingRegion'] as const;

export const StorageFormS3 = ({
  data,
  onSubmit,
  isSubmitting,
  onTest,
  isTesting,
  onDelete,
  isDeleting,
  onClose,
}: Props) => {
  const { t } = useTranslate();

  const isEdit = data?.id !== undefined;
  const savedConfig = data?.s3ContentStorageConfig;
  const canKeepSavedKeys = (values: FormResult) =>
    !!savedConfig &&
    TARGET_FIELDS.every(
      (field) => values.s3ContentStorageConfig?.[field] === savedConfig[field]
    );

  return (
    <Formik
      initialValues={{
        name: data?.name ?? '',
        publicUrlPrefix: data?.publicUrlPrefix ?? '',
        s3ContentStorageConfig: {
          bucketName: savedConfig?.bucketName ?? '',
          accessKey: '',
          secretKey: '',
          path: savedConfig?.path ?? '',
          endpoint: savedConfig?.endpoint ?? '',
          signingRegion: savedConfig?.signingRegion ?? '',
          publicRead: savedConfig?.publicRead ?? false,
        },
      }}
      onSubmit={(values) => {
        onSubmit(values);
      }}
      validationSchema={Yup.lazy((values: FormResult) =>
        canKeepSavedKeys(values)
          ? Validation.STORAGE_FORM_S3_UPDATE
          : Validation.STORAGE_FORM_S3_CREATE
      )}
    >
      {({ submitForm, validateForm, values, setTouched }) => {
        const savedKeyProps = canKeepSavedKeys(values)
          ? {
              placeholder: `<${t('storage_form_keep_as_is')}>`,
              InputLabelProps: { shrink: true },
            }
          : undefined;

        return (
          <Form>
            <DialogContent>
              <TextField
                size="small"
                name="name"
                label={t('storage_form_name')}
                data-cy="storage-form-name"
              />
              <TextField
                size="small"
                name="s3ContentStorageConfig.bucketName"
                label="Bucket name"
                data-cy="storage-form-s3-bucket-name"
              />
              <TextField
                size="small"
                name="s3ContentStorageConfig.path"
                label={
                  <LabelHint title={t('storage_form_s3_path_hint')}>
                    Path prefix
                  </LabelHint>
                }
                data-cy="storage-form-s3-path"
              />
              <TextField
                size="small"
                name="s3ContentStorageConfig.accessKey"
                label={
                  <LabelHint title={t('storage_form_s3_access_key_hint')}>
                    Access key
                  </LabelHint>
                }
                {...savedKeyProps}
                inputProps={{ 'aria-label': 'Access key' }}
                data-cy="storage-form-s3-access-key"
              />
              <TextField
                size="small"
                name="s3ContentStorageConfig.secretKey"
                label="Secret key"
                {...savedKeyProps}
                inputProps={{ 'aria-label': 'Secret key' }}
                data-cy="storage-form-s3-secret-key"
              />
              <TextField
                size="small"
                name="s3ContentStorageConfig.endpoint"
                label={
                  <LabelHint
                    title={t('storage_form_s3_endpoint_hint', {
                      awsExample: 'https://s3.eu-central-1.amazonaws.com',
                      r2Example:
                        'https://<account-id>.r2.cloudflarestorage.com',
                    })}
                  >
                    Endpoint
                  </LabelHint>
                }
                data-cy="storage-form-s3-endpoint"
              />
              <TextField
                size="small"
                name="s3ContentStorageConfig.signingRegion"
                label={
                  <LabelHint title={t('storage_form_s3_signing_region_hint')}>
                    Signing region
                  </LabelHint>
                }
                data-cy="storage-form-s3-signing-region"
              />
              <TextField
                size="small"
                name="publicUrlPrefix"
                label={
                  <LabelHint
                    title={t('storage_form_s3_public_url_prefix_hint', {
                      awsExample:
                        'https://<bucket-name>.s3.eu-central-1.amazonaws.com',
                      r2Example:
                        'https://<account-id>.r2.cloudflarestorage.com/<bucket-name>',
                    })}
                  >
                    {t('storage_form_public_url_prefix')}
                  </LabelHint>
                }
                data-cy="storage-form-public-url-prefix"
              />
              <FormControlLabel
                control={
                  <Checkbox
                    name="s3ContentStorageConfig.publicRead"
                    data-cy="storage-form-s3-public-read"
                  />
                }
                label={
                  <LabelHint title={t('storage_form_s3_public_read_hint')}>
                    {t('storage_form_s3_public_read')}
                  </LabelHint>
                }
              />
            </DialogContent>
            <StorageFormActions
              onSubmit={submitForm}
              isSubmitting={isSubmitting}
              onTest={async () => {
                const errors = await validateForm();
                if (Object.keys(errors).length > 0) {
                  setTouched(setNestedObjectValues(errors, true));
                  return;
                }
                onTest(values);
              }}
              isTesting={isTesting}
              onDelete={isEdit ? onDelete : undefined}
              isDeleting={isDeleting}
              onClose={onClose}
            />
          </Form>
        );
      }}
    </Formik>
  );
};
