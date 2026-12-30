import { ReactNode, useId } from 'react';
import {
  FormControl,
  Select,
  styled,
  SxProps,
  Typography,
} from '@mui/material';

export const StyledFilterSelect = styled(Select)`
  width: 200px;
  height: 40px;
  & .MuiSelect-select {
    display: flex;
    align-items: center;
  }
`;

export const StyledFilterValue = styled(Typography)`
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
  margin: -2px 0px;
`;

type Props = {
  name: string;
  value: string[];
  summary: string;
  menuSx: SxProps;
  children: ReactNode;
  'data-cy': string;
};

export const ActivitySelect = ({
  name,
  value,
  summary,
  menuSx,
  children,
  'data-cy': dataCy,
}: Props) => {
  const id = useId();
  return (
    <FormControl variant="outlined" size="small" data-cy={dataCy}>
      <span id={`${id}-name`} hidden>
        {name}
      </span>
      <StyledFilterSelect
        multiple
        displayEmpty
        value={value}
        labelId={`${id}-name`}
        id={`${id}-value`}
        renderValue={() => (
          <StyledFilterValue
            color={value.length ? 'textPrimary' : 'textSecondary'}
            variant="body1"
          >
            {summary}
          </StyledFilterValue>
        )}
        MenuProps={{ variant: 'menu', PaperProps: { sx: menuSx } }}
      >
        {children}
      </StyledFilterSelect>
    </FormControl>
  );
};
