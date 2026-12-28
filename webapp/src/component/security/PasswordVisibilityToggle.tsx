import { IconButton, Tooltip } from '@mui/material';
import { useTranslate } from '@tolgee/react';
import { Eye, EyeOff } from '@untitled-ui/icons-react';

type Props = {
  visible: boolean;
  onToggle: () => void;
};

export const PasswordVisibilityToggle = ({ visible, onToggle }: Props) => {
  const { t } = useTranslate();

  return (
    <Tooltip
      title={
        visible
          ? t('sign_up_form_hide_password')
          : t('sign_up_form_show_password')
      }
    >
      <IconButton
        size="small"
        onClick={onToggle}
        tabIndex={-1}
        data-cy="password-visibility-toggle"
      >
        {visible ? <EyeOff /> : <Eye />}
      </IconButton>
    </Tooltip>
  );
};
