import { getDiffVersion } from './activityTools';
import { T } from '@tolgee/react';
import {
  ContentDeliveryConfigReferenceData,
  EntityEnum,
  EntityOptions,
  KeyReferenceData,
  Reference,
  WebhookConfigReferenceData,
} from './types';
import { BranchReferenceData } from '../../eeSetup/EeModuleType';

export const activityEntities: Record<EntityEnum, EntityOptions> = {
  Translation: {
    label(params) {
      return <T keyName="activity_entity_translation" params={params} />;
    },
    description: ['key'],
    fields: {
      text: { type: 'text' },
      state: { type: 'translation_state' },
      autoTranslation: {
        type: 'translation_auto',
        compute: ({ auto, mtProvider }) => mtProvider || auto || undefined,
      },
      outdated: { type: 'outdated' },
      labels: {
        type: 'translation_labels',
        label(params) {
          return (
            <T keyName="activity_entity_translation.labels" params={params} />
          );
        },
      },
    },
    references: ({ relations }) => {
      const result: Reference[] = [];
      const keyRef = getKeyWithLanguages(relations);
      if (keyRef) {
        result.push(keyRef);
      }
      return result;
    },
  },
  Language: {
    label(params) {
      return <T keyName="activity_entity_language" params={params} />;
    },
    fields: {
      tag: {
        label(params) {
          return (
            <T keyName="activity_entity_translation.tag" params={params} />
          );
        },
      },
      name: {
        label(params) {
          return (
            <T keyName="activity_entity_translation.name" params={params} />
          );
        },
      },
      flagEmoji: {
        label(params) {
          return (
            <T
              keyName="activity_entity_translation.flag_emoji"
              params={params}
            />
          );
        },
        type: 'language_flag',
      },
    },
    references: ({ modifications, description }) => {
      const result: Reference[] = [];
      const newData = getDiffVersion('new', modifications);
      const data = {
        ...(Object.values(newData).some(Boolean)
          ? newData
          : getDiffVersion('old', modifications)),
        ...description,
      };
      if (data.tag && data.name) {
        result.push({
          type: 'language',
          language: data,
        });
      }

      return result;
    },
  },
  Key: {
    label(params) {
      return <T keyName="activity_entity_key" params={params} />;
    },
    fields: {
      name: {
        label(params) {
          return <T keyName="activity_entity_key.name" params={params} />;
        },
      },
      namespace: {
        type: 'namespace',
        label(params) {
          return <T keyName="activity_entity_key.namespace" params={params} />;
        },
      },
      maxCharLimit: {
        label(params) {
          return (
            <T keyName="activity_entity_key.max_char_limit" params={params} />
          );
        },
      },
    },
    references: ({
      modifications,
      entityId,
      exists,
      description,
      relations,
    }) => {
      const result: Reference[] = [];
      const newData = getDiffVersion('new', modifications);
      const data = newData.name
        ? newData
        : getDiffVersion('old', modifications);
      const keyName = data.name || description?.name;
      const namespace = relations?.namespace?.data?.name;
      if (keyName) {
        result.push({
          type: 'key',
          exists,
          id: entityId,
          keyName: keyName,
          namespace: namespace as unknown as string,
        });
      }
      return result;
    },
  },
  KeyMeta: {
    label(params) {
      return <T keyName="activity_entity_key_meta" params={params} />;
    },
    fields: {
      description: {
        type: 'text',
        label(params) {
          return (
            <T keyName="activity_entity_key_meta.description" params={params} />
          );
        },
      },
      tags: {
        type: 'key_tags',
        label(params) {
          return <T keyName="activity_entity_key_meta.tags" params={params} />;
        },
      },
      usageContext: {
        type: 'key_usage_context',
        label(params) {
          return (
            <T
              keyName="activity_entity_key_meta.usage_context"
              defaultValue="used in"
              params={params}
            />
          );
        },
      },
    },
    references: ({ relations }) => {
      const result: Reference[] = [];
      const keyRef = getKeyWithLanguages(relations);
      if (keyRef) {
        result.push(keyRef);
      }
      return result;
    },
  },
  TranslationComment: {
    label(params) {
      return (
        <T keyName="activity_entity_translation_comment" params={params} />
      );
    },
    description: ['comment'],
    fields: {
      text: {
        type: 'text',
      },
      state: {
        type: 'comment_state',
      },
    },
    references: ({ relations, description }) => {
      const result: Reference[] = [];
      // @ts-ignore
      const translationRelations = relations?.translation?.relations;
      const keyRef = getKeyWithLanguages(translationRelations);
      if (keyRef) {
        result.push(keyRef);
      }
      if (description?.text) {
        result.push({ type: 'comment', text: description.text as any });
      }
      return result;
    },
  },
  Screenshot: {
    label(params) {
      return <T keyName="activity_entity_screenshot" params={params} />;
    },
    fields: {},
    references: ({ relations }) => {
      const result: Reference[] = [];
      const keyRef = getKeyWithLanguages(relations);
      if (keyRef) {
        result.push(keyRef);
      }
      return result;
    },
  },
  Project: {
    label(params) {
      return <T keyName="activity_entity_project" params={params} />;
    },
    fields: {
      useAiReview: {
        type: 'ai_review_enabled',
        label() {
          return (
            <T
              keyName="activity_entity_project.use_ai_review"
              defaultValue="AI review"
            />
          );
        },
      },
      aiApprovedSourceChangeAction: {
        type: 'text',
        label() {
          return (
            <T
              keyName="activity_entity_project.ai_approved_source_change"
              defaultValue="Approved by AI, on source change"
            />
          );
        },
      },
      humanEditedSourceChangeAction: {
        type: 'text',
        label() {
          return (
            <T
              keyName="activity_entity_project.human_edited_source_change"
              defaultValue="Edited by a human, on source change"
            />
          );
        },
      },
      humanReviewedSourceChangeAction: {
        type: 'text',
        label() {
          return (
            <T
              keyName="activity_entity_project.human_reviewed_source_change"
              defaultValue="Reviewed by a human, on source change"
            />
          );
        },
      },
      name: {
        label(params) {
          return <T keyName="activity_entity_project.name" params={params} />;
        },
      },
      description: {
        label(params) {
          return (
            <T keyName="activity_entity_project.description" params={params} />
          );
        },
      },
      suggestionsMode: {
        label(params) {
          return (
            <T
              keyName="activity_entity_project.suggestion_mode"
              params={params}
            />
          );
        },
      },
      translationProtection: {
        label(params) {
          return (
            <T
              keyName="activity_entity_project.translation_protection"
              params={params}
            />
          );
        },
      },
      baseLanguage: {
        type: 'project_language',
        label(params) {
          return (
            <T keyName="activity_entity_project.language" params={params} />
          );
        },
      },
      defaultNamespace: {
        type: 'default_namespace',
        label(params) {
          return <T keyName="activity_entity_project.default_namespace" />;
        },
      },
    },
  },
  Namespace: {
    label(params) {
      return <T keyName="activity_entity_namespace" params={params} />;
    },
    fields: {
      name: {
        type: 'namespace',
        label(params) {
          return <T keyName="activity_entity_namespace.name" params={params} />;
        },
      },
    },
  },
  Params: {
    label() {
      return <T keyName="activity_entity_params" />;
    },
    fields: {
      sourceLanguageId: {
        type: 'batch_language_id',
        label() {
          return <T keyName="activity_entity_params.source_language_id" />;
        },
      },
      targetLanguageIds: {
        type: 'batch_language_ids',
        label() {
          return <T keyName="activity_entity_params.target_language_ids" />;
        },
      },
      languageIds: {
        type: 'batch_language_ids',
        label() {
          return <T keyName="activity_entity_params.target_language_ids" />;
        },
      },
      state: {
        type: 'batch_translation_state',
        label() {
          return <T keyName="activity_entity_params.state" />;
        },
      },
      tags: {
        type: 'batch_key_tag_list',
        label() {
          return <T keyName="activity_entity_params.tags" />;
        },
      },
      namespace: {
        type: 'batch_namespace',
        label() {
          return <T keyName="activity_entity_params.namespace" />;
        },
      },
    },
  },
  ContentDeliveryConfig: {
    label() {
      return <T keyName="activity_entity_content_delivery_config" />;
    },
    references: ({ modifications, description }) => {
      const name = (modifications?.['name']?.new ||
        modifications?.['name']?.old ||
        description?.['name']) as unknown as string | null | undefined;
      return name
        ? ([
            { type: 'content_delivery_config', name: name },
          ] as ContentDeliveryConfigReferenceData[])
        : undefined;
    },
    fields: {
      name: {
        type: 'text',
        label() {
          return <T keyName="activity_entity_content_delivery_config.name" />;
        },
      },
      format: {
        type: 'text',
        label() {
          return <T keyName="activity_entity_content_delivery_config.format" />;
        },
      },

      filterState: {
        type: 'state_array',
        label() {
          return (
            <T keyName="activity_entity_content_delivery_config.filterState" />
          );
        },
      },
      languages: {
        type: 'language_tags',
        label() {
          return (
            <T keyName="activity_entity_content_delivery_config.languageTags" />
          );
        },
      },
      supportArrays: {
        type: 'batch_boolean',
        label() {
          return (
            <T keyName="activity_entity_content_delivery_config.supportArrays" />
          );
        },
      },
    },
  },
  ContentStorage: {
    label() {
      return <T keyName="activity_entity_content_storage" />;
    },
    references: ({ modifications, description }) => {
      const name = (modifications?.['name']?.new ||
        modifications?.['name']?.old ||
        description?.['name']) as unknown as string | null | undefined;
      return name
        ? ([
            { type: 'content_delivery_config', name: name },
          ] as ContentDeliveryConfigReferenceData[])
        : undefined;
    },
    fields: {
      name: {
        type: 'text',
        label() {
          return <T keyName="activity_entity_content_delivery_config.name" />;
        },
      },
    },
  },
  GitRepositoryConnection: {
    label() {
      return (
        <T
          keyName="activity_entity_git_repository_connection"
          defaultValue="Git repository"
        />
      );
    },
    fields: {
      repositoryFullName: {
        type: 'text',
        label() {
          return (
            <T
              keyName="activity_entity_git_repository_connection.repository"
              defaultValue="Repository"
            />
          );
        },
      },
    },
  },
  WebhookConfig: {
    label() {
      return <T keyName="activity_entity_webhook_config" />;
    },
    references: ({ modifications, description }) => {
      const name = (modifications?.['url']?.new ||
        modifications?.['url']?.old ||
        description?.['url']) as unknown as string | null | undefined;
      return name
        ? ([
            { type: 'webhook_config', url: name },
          ] as WebhookConfigReferenceData[])
        : undefined;
    },
    fields: {
      url: {
        type: 'text',
        label() {
          return <T keyName="activity_entity_content_delivery_config.name" />;
        },
      },
    },
  },
  Task: {
    label() {
      return <T keyName="activity_entity_task" />;
    },
    fields: {
      name: {
        type: 'text',
        label() {
          return <T keyName="activity_entity_task.name" />;
        },
      },
      type: {
        type: 'task_type',
        label() {
          return <T keyName="activity_entity_task.type" />;
        },
      },
      state: {
        type: 'task_state',
        label() {
          return <T keyName="activity_entity_task.state" />;
        },
      },
      description: {
        type: 'text',
        label() {
          return <T keyName="activity_entity_task.description" />;
        },
      },
      dueDate: {
        type: 'date',
        label() {
          return <T keyName="activity_entity_task.due_date" />;
        },
      },
    },
    references: (props) => {
      const result: Reference[] = [];
      const name = props.description?.name ?? props.modifications?.name?.new;
      const taskType =
        props.description?.type ?? props.modifications?.description?.new;
      const number =
        props.description?.number ?? props.modifications?.number?.new;
      if (name && taskType && number) {
        result.push({
          type: 'task',
          taskType: taskType as any,
          name: name as unknown as string,
          number: Number(number),
        });
      }
      return result;
    },
  },
  Label: {
    label(params) {
      return <T keyName="activity_entity_translation_label" params={params} />;
    },
    fields: {
      name: {
        type: 'text',
        label(params) {
          return (
            <T
              keyName="activity_entity_translation_label.name"
              params={params}
            />
          );
        },
      },
      color: {
        type: 'text',
        label(params) {
          return (
            <T
              keyName="activity_entity_translation_label.color"
              params={params}
            />
          );
        },
      },
      description: {
        type: 'text',
        label(params) {
          return (
            <T
              keyName="activity_entity_translation_label.description"
              params={params}
            />
          );
        },
      },
    },
  },
  TranslationSuggestion: {
    label(params) {
      return <T keyName="activity_entity_suggestion" params={params} />;
    },
    description: ['key'],
    fields: {
      translation: {
        type: 'text',
        label: () => <T keyName="activity_entity_suggestion.translation" />,
      },
      state: {
        type: 'text',
        label: () => <T keyName="activity_entity_suggestion.state" />,
      },
    },
    references: ({ relations }) => {
      const result: Reference[] = [];
      const keyRef = getKeyWithLanguages(relations);
      if (keyRef) {
        result.push(keyRef);
      }
      return result;
    },
  },
  TranslationQaIssue: {
    label(params) {
      return <T keyName="activity_entity_qa_issue" params={params} />;
    },
    fields: {
      state: {
        type: 'qa_issue_state',
      },
    },
    references: ({ relations }) => {
      const result: Reference[] = [];
      const translationRelations = relations?.translation?.relations;
      const keyRef = getKeyWithLanguages(translationRelations);
      if (keyRef) {
        result.push(keyRef);
      }
      return result;
    },
  },
  Branch: {
    label(params) {
      return <T keyName="activity_entity_branch" params={params} />;
    },
    fields: {
      name: {
        type: 'text',
        label(params) {
          return <T keyName="activity_entity_branch.name" params={params} />;
        },
      },
      isProtected: {
        type: 'branch_protected',
        label(params) {
          return (
            <T keyName="activity_entity_branch.is_protected" params={params} />
          );
        },
      },
    },
    references: ({ modifications, description }) => {
      const name = (modifications?.['name']?.new ||
        modifications?.['name']?.old ||
        description?.['name']) as unknown as string | null | undefined;
      return name
        ? ([{ type: 'branch', name: name }] as BranchReferenceData[])
        : undefined;
    },
  },
  Prompt: {
    label() {
      return <T keyName="activity_entity_prompt" defaultValue="AI prompt" />;
    },
    fields: {
      name: {
        type: 'text',
        label() {
          return (
            <T keyName="activity_entity_prompt.name" defaultValue="Name" />
          );
        },
      },
    },
  },
  AiReviewRule: {
    label() {
      return (
        <T
          keyName="activity_entity_ai_review_rule"
          defaultValue="AI review rule"
        />
      );
    },
    fields: {
      name: {
        type: 'text',
        label() {
          return (
            <T
              keyName="activity_entity_ai_review_rule.name"
              defaultValue="Name"
            />
          );
        },
      },
      enabled: {
        type: 'ai_review_enabled',
        label() {
          return (
            <T
              keyName="activity_entity_ai_review_rule.enabled"
              defaultValue="Enabled"
            />
          );
        },
      },
      mode: {
        type: 'text',
        label() {
          return (
            <T
              keyName="activity_entity_ai_review_rule.mode"
              defaultValue="Mode"
            />
          );
        },
      },
      threshold: {
        type: 'text',
        label() {
          return (
            <T
              keyName="activity_entity_ai_review_rule.threshold"
              defaultValue="Threshold"
            />
          );
        },
      },
      never: {
        type: 'text',
        label() {
          return (
            <T
              keyName="activity_entity_ai_review_rule.never"
              defaultValue="Never auto-review"
            />
          );
        },
      },
    },
  },
};

const getKeyWithLanguages = (relations: any): KeyReferenceData | undefined => {
  if (relations?.key?.data?.name) {
    const language = relations.language?.data as any;
    const key = relations.key;
    const namespace = key.relations?.namespace?.data?.name as string;
    return {
      type: 'key',
      keyName: key.data.name as unknown as string,
      namespace,
      exists: key.exists,
      id: key.entityId,
      languages: language ? [language] : [],
    };
  }
  return undefined;
};
