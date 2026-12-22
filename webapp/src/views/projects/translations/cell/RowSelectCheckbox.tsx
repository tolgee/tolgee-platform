import React from 'react';
import { Checkbox, Tooltip } from '@mui/material';
import { useTranslate } from '@tolgee/react';

import { stopBubble } from 'tg.fixtures/eventHandler';
import { wrapIf } from 'tg.fixtures/wrapIf';
import {
  useTranslationsActions,
  useTranslationsSelector,
} from 'tg.views/projects/translations/context/TranslationsContext';

type Props = {
  keyId: number;
  className?: string;
};

export const RowSelectCheckbox = ({ keyId, className }: Props) => {
  const { t } = useTranslate();
  const { toggleSelect, groupToggleSelect } = useTranslationsActions();
  const isSelected = useTranslationsSelector((c) =>
    c.selection.includes(keyId)
  );
  const somethingSelected = useTranslationsSelector((c) =>
    Boolean(c.selection.length)
  );

  const handleToggleSelect = (e: React.PointerEvent) => {
    if (e.nativeEvent.shiftKey) {
      groupToggleSelect(keyId);
    } else {
      toggleSelect(keyId);
    }
  };

  return (
    <>
      {wrapIf(
        somethingSelected && !isSelected,
        <Checkbox
          className={className}
          size="small"
          checked={isSelected}
          onChange={handleToggleSelect as any}
          onClick={stopBubble()}
          data-cy="translations-row-checkbox"
        />,
        <Tooltip
          title={t('translations_checkbox_select_multiple_hint')}
          enterDelay={1000}
          enterNextDelay={1000}
          disableInteractive
        >
          <div />
        </Tooltip>
      )}
    </>
  );
};
