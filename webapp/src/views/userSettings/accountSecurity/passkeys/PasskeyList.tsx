import { styled } from '@mui/material';

import { components } from 'tg.service/apiSchema.generated';
import { useGlobalActions } from 'tg.globalContext/GlobalContext';
import { PasskeyItem } from 'tg.views/userSettings/accountSecurity/passkeys/PasskeyItem';

type PasskeyModel = components['schemas']['PasskeyModel'];

const StyledList = styled('div')`
  border: 1px solid ${({ theme }) => theme.palette.divider};
  border-radius: ${({ theme }) => theme.shape.borderRadius * 2}px;
  margin-top: ${({ theme }) => theme.spacing(2)};
`;

type Props = {
  passkeys: PasskeyModel[];
  onRename?: (passkey: PasskeyModel) => void;
};

export const PasskeyList = ({ passkeys, onRename }: Props) => {
  const { refetchInitialData } = useGlobalActions();

  return (
    <StyledList data-cy="passkeys-list">
      {passkeys.map((passkey) => (
        <PasskeyItem
          key={passkey.id}
          passkey={passkey}
          onRename={onRename && (() => onRename(passkey))}
          onDeleted={refetchInitialData}
        />
      ))}
    </StyledList>
  );
};
