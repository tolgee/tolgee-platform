import { useProjectPermissions } from 'tg.hooks/useProjectPermissions';
import { useSatisfiesPermissionWithBranching } from 'tg.hooks/useSatisfiesPermissionWithBranching';
import { useTranslate } from '@tolgee/react';
import { OperationDelete } from './OperationDelete';
import { OperationMachineTranslate } from './OperationMachineTranslate';
import { OperationPreTranslate } from './OperationPreTranslate';
import { OperationMarkAsTranslated } from './OperationMarkAsTranslated';
import { OperationMarkAsReviewed } from './OperationMarkAsReviewed';
import { OperationAddTags } from './OperationAddTags';
import { OperationRemoveTags } from './OperationRemoveTags';
import { OperationChangeNamespace } from './OperationChangeNamespace';
import { OperationCopyTranslations } from './OperationCopyTranslations';
import { OperationClearTranslations } from './OperationClearTranslations';
import { OperationExportTranslations } from './OperationExportTranslations';
import { FC } from 'react';
import { BatchActions, OperationProps } from './types';
import { createMultiAdder } from 'tg.fixtures/pluginAdder';
import { useAddBatchOperations as useAddEeBatchOperations } from 'tg.ee';
import { useTranslationsSelector } from 'tg.views/projects/translations/context/TranslationsContext';

export type BatchOperation = {
  id: BatchActions;
  label: string;
  enabled: boolean;
  hidden?: boolean;
  divider?: boolean;
  component: FC<React.PropsWithChildren<OperationProps>>;
};

export const addOperations = createMultiAdder<BatchOperation>({
  referencingProperty: 'id',
});

export type BatchOperationAdder = ReturnType<typeof addOperations>;

export const useBatchOperations = () => {
  const { satisfiesPermission } = useProjectPermissions();
  const satisfiesPermissionWithBranching =
    useSatisfiesPermissionWithBranching();
  const { t } = useTranslate();
  const documentMode = useTranslationsSelector(
    (c) => c.documentId !== undefined
  );

  const canEditKey = satisfiesPermissionWithBranching('keys.edit');
  const canDeleteKey = satisfiesPermissionWithBranching('keys.delete');
  const canMachineTranslate = satisfiesPermissionWithBranching(
    'translations.batch-machine'
  );
  const canPretranslate = satisfiesPermissionWithBranching(
    'translations.batch-by-tm'
  );
  const canChangeState = satisfiesPermissionWithBranching(
    'translations.state-edit'
  );
  const canViewTranslations = satisfiesPermission('translations.view');
  const canEditTranslations =
    satisfiesPermissionWithBranching('translations.edit');

  const publicOperations: BatchOperation[] = [
    {
      id: 'machine_translate',
      label: t('batch_operations_machine_translate'),
      enabled: canMachineTranslate,
      component: OperationMachineTranslate,
    },
    {
      id: 'pre_translate',
      label: t('batch_operations_pre_translate'),
      enabled: canPretranslate,
      component: OperationPreTranslate,
    },
    {
      id: 'mark_as_translated',
      label: t('batch_operations_mark_as_translated'),
      enabled: canChangeState,
      component: OperationMarkAsTranslated,
    },
    {
      id: 'mark_as_reviewed',
      label: t('batch_operations_mark_as_reviewed'),
      enabled: canChangeState,
      component: OperationMarkAsReviewed,
    },
    {
      id: 'copy_translations',
      label: t('batch_operations_copy_translations'),
      enabled: canEditTranslations,
      component: OperationCopyTranslations,
    },
    {
      id: 'clear_translations',
      label: t('batch_operation_clear_translations'),
      enabled: canEditTranslations,
      component: OperationClearTranslations,
    },
    {
      id: 'export_translations',
      label: t('batch_operations_export_translations'),
      enabled: canViewTranslations,
      hidden: documentMode,
      component: OperationExportTranslations,
    },
    {
      id: 'add_tags',
      label: t('batch_operations_add_tags'),
      divider: true,
      enabled: canEditKey,
      hidden: documentMode,
      component: OperationAddTags,
    },
    {
      id: 'remove_tags',
      label: t('batch_operations_remove_tags'),
      enabled: canEditKey,
      hidden: documentMode,
      component: OperationRemoveTags,
    },
    {
      id: 'change_namespace',
      label: t('batch_operations_change_namespace'),
      enabled: canEditKey,
      hidden: documentMode,
      component: OperationChangeNamespace,
    },
    {
      id: 'delete',
      divider: true,
      label: t('batch_operations_delete'),
      enabled: canDeleteKey,
      hidden: documentMode,
      component: OperationDelete,
    },
  ];

  const addEeBatchOperations = useAddEeBatchOperations();

  const operations = addEeBatchOperations(publicOperations);

  function findOperation(id?: string) {
    return operations.find((o) => o.id === id);
  }

  return {
    operations,
    findOperation,
  };
};
