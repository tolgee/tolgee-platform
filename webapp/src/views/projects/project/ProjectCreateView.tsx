import { FunctionComponent } from 'react';
import { Box, Typography } from '@mui/material';
import { T, useTranslate } from '@tolgee/react';
import { FormikProps } from 'formik';
import { useHistory } from 'react-router-dom';

import { TextField } from 'tg.component/common/form/fields/TextField';
import { BaseFormView } from 'tg.component/layout/BaseFormView';
import { DashboardPage } from 'tg.component/layout/DashboardPage';
import { Validation } from 'tg.constants/GlobalValidationSchema';
import { LINKS, PARAMS } from 'tg.constants/links';
import { components } from 'tg.service/apiSchema.generated';
import { useApiMutation, useApiQuery } from 'tg.service/http/useQueryApi';
import {
  useEnabledFeatures,
  usePreferredOrganization,
} from 'tg.globalContext/helpers';
import { OrganizationSwitch } from 'tg.component/organizationSwitch/OrganizationSwitch';
import { messageService } from 'tg.service/MessageService';
import { ModeSelector } from 'tg.component/common/ModeSelector';

import { BaseLanguageSelect } from 'tg.views/projects/project/components/BaseLanguageSelect';
import { CreateProjectLanguagesArrayField } from 'tg.views/projects/project/components/CreateProjectLanguagesArrayField';
import { useGlobalActions } from 'tg.globalContext/GlobalContext';

export type CreateProjectValueType =
  components['schemas']['CreateProjectRequest'];

export const ProjectCreateView: FunctionComponent<
  React.PropsWithChildren<unknown>
> = () => {
  const history = useHistory();
  const { quickStartCompleteStep } = useGlobalActions();
  const createProjectLoadable = useApiMutation({
    url: '/v2/projects',
    method: 'post',
    fetchOptions: { disableErrorNotification: true },
    invalidatePrefix: '/v2/projects',
  });
  const { t } = useTranslate();
  const { preferredOrganization, updatePreferredOrganization } =
    usePreferredOrganization();
  const { isEnabled } = useEnabledFeatures();

  const onSubmit = (values: CreateProjectValueType) => {
    values.name = values.name.trim();
    values.languages = values.languages.filter((l) => !!l);
    createProjectLoadable.mutate(
      {
        content: {
          'application/json': values,
        },
      },
      {
        onSuccess(data) {
          updatePreferredOrganization(values.organizationId);
          messageService.success(<T keyName="project_created_message" />);
          history.push(
            (data.type === 'DOCUMENTS'
              ? LINKS.PROJECT_DOCUMENTS
              : LINKS.PROJECT_DASHBOARD
            ).build({ [PARAMS.PROJECT_ID]: data.id })
          );
          quickStartCompleteStep('new_project');
        },
      }
    );
  };

  const organizationsLoadable = useApiQuery({
    url: '/v2/organizations',
    method: 'get',
    query: {
      size: 100,
      filterCurrentUserOwner: true,
    },
  });

  const initialValues: CreateProjectValueType = {
    name: '',
    languages: [
      { tag: 'en', name: 'English', originalName: 'English', flagEmoji: '🇬🇧' },
    ],
    organizationId: preferredOrganization?.id || 0,
    baseLanguageTag: 'en',
    icuPlaceholders: true,
    type: 'STRINGS',
  };

  return (
    <DashboardPage>
      <BaseFormView
        maxWidth="narrow"
        windowTitle={t('create_project_view')}
        title={t('create_project_view')}
        initialValues={initialValues}
        loading={organizationsLoadable.isLoading}
        onSubmit={onSubmit}
        saveActionLoadable={createProjectLoadable}
        validationSchema={Validation.PROJECT_CREATION(t)}
        switcher={<OrganizationSwitch ownedOnly />}
      >
        {(props: FormikProps<CreateProjectValueType>) => {
          return (
            <Box>
              <Box sx={{ mb: 1 }}>
                <Typography variant="h6">
                  <T keyName="create_project_name_label" />
                </Typography>
                <TextField
                  size="small"
                  autoFocus
                  data-cy="project-name-field"
                  name="name"
                  required={true}
                />
              </Box>
              {isEnabled('DOCUMENT_TRANSLATION') && (
                <Box mt={2}>
                  <Typography variant="h6" mb={1}>
                    <T keyName="project_create_type_label" />
                  </Typography>
                  <ModeSelector
                    value={props.values.type}
                    onChange={(type) => props.setFieldValue('type', type)}
                    options={[
                      {
                        value: 'STRINGS',
                        title: <T keyName="project_type_strings_title" />,
                        description: (
                          <T keyName="project_type_strings_description" />
                        ),
                        dataCy: 'project-type-strings',
                      },
                      {
                        value: 'DOCUMENTS',
                        title: <T keyName="project_type_documents_title" />,
                        description: (
                          <T keyName="project_type_documents_description" />
                        ),
                        dataCy: 'project-type-documents',
                      },
                    ]}
                  />
                </Box>
              )}
              <Box mb={2}>
                <Typography variant="h6">
                  <T keyName="project_create_languages_title" />
                </Typography>
              </Box>
              <CreateProjectLanguagesArrayField />
              <Box mt={4} mb={4} maxWidth={200}>
                <Typography variant="h6">
                  <T keyName="project_create_base_language_label" />
                </Typography>
                <BaseLanguageSelect
                  valueKey="tag"
                  name="baseLanguageTag"
                  languages={props.values.languages!}
                />
              </Box>
            </Box>
          );
        }}
      </BaseFormView>
    </DashboardPage>
  );
};
