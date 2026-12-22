import { Box, MenuItem, Select, Typography, styled } from '@mui/material';
import { useTranslate } from '@tolgee/react';

import { components } from 'tg.service/apiSchema.generated';
import { useApiMutation, useApiQuery } from 'tg.service/http/useQueryApi';
import { useProject } from 'tg.hooks/useProject';
import { useProjectPermissions } from 'tg.hooks/useProjectPermissions';
import { useAiReviewActive } from 'tg.ee.module/aiReview/hooks/useAiReviewActive';
import { useAiReviewFeatureEnabled } from 'tg.ee.module/aiReview/hooks/useAiReviewFeatureEnabled';

type SourceChangeSettingsModel =
  components['schemas']['SourceChangeSettingsModel'];
type SourceChangeAction = SourceChangeSettingsModel['humanEdited'];
type Field = 'aiApproved' | 'humanEdited' | 'humanReviewed';

const StyledRows = styled(Box)`
  border: 1px solid ${({ theme }) => theme.palette.divider1};
  border-radius: ${({ theme }) => theme.shape.borderRadius * 2}px;
`;

const StyledRow = styled(Box)`
  display: grid;
  grid-template-columns: 1fr auto;
  align-items: center;
  gap: ${({ theme }) => theme.spacing(3)};
  padding: ${({ theme }) => theme.spacing(1.5, 2)};

  & + & {
    border-top: 1px solid ${({ theme }) => theme.palette.divider1};
  }
`;

const StyledLockedHint = styled(Typography)`
  color: ${({ theme }) => theme.palette.text.secondary};
`;

export const SourceChangeSettings = () => {
  const { t } = useTranslate();
  const project = useProject();
  const { satisfiesPermission } = useProjectPermissions();
  const canEdit = satisfiesPermission('project.edit');
  const aiReviewFeature = useAiReviewFeatureEnabled();
  const aiReviewActive = useAiReviewActive();

  const settingsLoadable = useApiQuery({
    url: '/v2/projects/{projectId}/source-change-settings',
    method: 'get',
    path: { projectId: project.id },
  });

  const updateMutation = useApiMutation({
    url: '/v2/projects/{projectId}/source-change-settings',
    method: 'put',
    invalidatePrefix: '/v2/projects/{projectId}/source-change-settings',
  });

  const settings = settingsLoadable.data;
  if (!aiReviewFeature || !settings) {
    return null;
  }

  const handleChange = (field: Field, action: SourceChangeAction) =>
    updateMutation.mutate({
      path: { projectId: project.id },
      content: {
        'application/json': {
          aiApproved: settings.aiApproved,
          humanEdited: settings.humanEdited,
          humanReviewed: settings.humanReviewed,
          [field]: action,
        },
      },
    });

  type Row = {
    field: Field;
    label: string;
    hint: string;
    locked: boolean;
  };

  const aiApprovedRow: Row[] = aiReviewActive
    ? [
        {
          field: 'aiApproved',
          label: t('source_change_ai_approved_label'),
          hint: t('source_change_ai_approved_hint'),
          locked: settings.aiApprovedLocked,
        },
      ]
    : [];

  const rows: Row[] = [
    ...aiApprovedRow,
    {
      field: 'humanEdited',
      label: t('source_change_human_edited_label'),
      hint: t('source_change_human_edited_hint'),
      locked: false,
    },
    {
      field: 'humanReviewed',
      label: t('source_change_human_reviewed_label'),
      hint: t('source_change_human_reviewed_hint'),
      locked: settings.humanReviewedLocked,
    },
  ];

  return (
    <Box
      display="grid"
      gap={1.5}
      marginTop={4}
      data-cy="ai-review-source-change-settings"
    >
      <Typography variant="h6">{t('source_change_settings_title')}</Typography>
      <Typography color="textSecondary">
        {t('source_change_settings_description')}
      </Typography>
      <StyledRows>
        {rows.map((row) => (
          <StyledRow key={row.field}>
            <Box display="grid" gap={0.25}>
              <Typography>{row.label}</Typography>
              <Typography variant="body2" color="textSecondary">
                {row.hint}
              </Typography>
            </Box>
            <Box
              display="grid"
              gap={0.5}
              justifyItems="start"
              width={{ xs: 230, md: 320 }}
            >
              <Select
                size="small"
                fullWidth
                sx={{ minWidth: 0 }}
                value={settings[row.field]}
                disabled={!canEdit || row.locked || updateMutation.isLoading}
                onChange={(e) =>
                  handleChange(row.field, e.target.value as SourceChangeAction)
                }
                SelectDisplayProps={
                  {
                    'data-cy': 'source-change-select',
                    'data-cy-field': row.field,
                    'data-cy-selected': settings[row.field],
                  } as any
                }
              >
                <MenuItem
                  value="RETRANSLATE"
                  data-cy="source-change-select-item"
                  data-cy-action="RETRANSLATE"
                >
                  {t('source_change_action_retranslate')}
                </MenuItem>
                <MenuItem
                  value="MARK_OUTDATED"
                  data-cy="source-change-select-item"
                  data-cy-action="MARK_OUTDATED"
                >
                  {t('source_change_action_mark_outdated')}
                </MenuItem>
              </Select>
              {row.locked && (
                <StyledLockedHint
                  variant="caption"
                  data-cy="source-change-locked-hint"
                  data-cy-field={row.field}
                >
                  {t('source_change_locked_hint')}
                </StyledLockedHint>
              )}
            </Box>
          </StyledRow>
        ))}
      </StyledRows>
    </Box>
  );
};
