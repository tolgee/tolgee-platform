import { FunctionComponent } from 'react';
import { Box, styled, Tooltip } from '@mui/material';
import { useTranslate } from '@tolgee/react';
import { TRANSLATION_STATES } from 'tg.constants/translationStates';
import { getLanguageDirection } from 'tg.fixtures/getLanguageDirection';
import { formatDiff } from 'tg.component/activity/formatTools';
import { Field } from 'tg.component/activity/types';

export type TranslationCell = {
  changes: Field[];
  state?: string;
  text?: string;
  isCurrent?: boolean;
};

const StyledCell = styled(Box)`
  display: flex;
  gap: 10px;
  padding: ${({ theme }) => theme.spacing(1)};
  min-width: 0;
  overflow-wrap: anywhere;
  border-bottom: 1px solid ${({ theme }) => theme.palette.divider1};
`;

const StyledBar = styled('span')`
  flex: 0 0 3px;
  border-radius: 2px;
`;

const StyledContent = styled(Box)`
  display: grid;
  align-content: start;
  gap: ${({ theme }) => theme.spacing(0.5)};
  min-width: 0;
`;

const StyledSecondary = styled('div')`
  font-size: ${({ theme }) => theme.typography.caption.fontSize};
  color: ${({ theme }) => theme.palette.text.secondary};
`;

type Props = {
  cell?: TranslationCell;
  languageTag: string;
  diffEnabled: boolean;
};

export const ActivityTranslationCell: FunctionComponent<Props> = ({
  cell,
  languageTag,
  diffEnabled,
}) => {
  const { t } = useTranslate();
  if (!cell) return <StyledCell />;
  const color =
    TRANSLATION_STATES[cell.state as keyof typeof TRANSLATION_STATES]?.color;
  const showsText = !cell.changes.some((field) => field.name === 'text');
  const entityAttributes = cell.changes.length > 0 && {
    'data-cy': 'activity-detail-entity' as const,
    'data-cy-type': 'Translation',
  };
  return (
    <StyledCell {...entityAttributes}>
      <StyledBar style={{ background: color ?? 'transparent' }} />
      <StyledContent>
        {showsText && (
          <Tooltip
            title={cell.isCurrent ? t('activity_translation_current_text') : ''}
            describeChild
            disableInteractive
          >
            <Box
              dir={getLanguageDirection(languageTag)}
              color={cell.isCurrent ? 'text.secondary' : undefined}
            >
              {cell.text || '—'}
            </Box>
          </Tooltip>
        )}
        {cell.changes.map((field) => {
          const change = formatDiff({ ...field, diffEnabled });
          const Line = field.name === 'text' ? 'div' : StyledSecondary;
          return (
            change && (
              <Line
                key={field.name}
                data-cy="activity-detail-field"
                data-cy-type="Translation"
                data-cy-field={field.name}
              >
                {change}
              </Line>
            )
          );
        })}
      </StyledContent>
    </StyledCell>
  );
};
