import React from 'react';
import { Dialog, DialogTitle } from '@mui/material';

type Props = {
  open: boolean;
  onClose: () => void;
  title: React.ReactNode;
  dataCy: string;
  /** Blocks backdrop/escape dismissal only; explicit close buttons still work. */
  disableDismiss?: boolean;
  children: React.ReactNode;
};

export const AppRegisterDialogShell = ({
  open,
  onClose,
  title,
  dataCy,
  disableDismiss,
  children,
}: Props) => (
  <Dialog
    open={open}
    onClose={(_, reason) => {
      if (
        disableDismiss &&
        (reason === 'backdropClick' || reason === 'escapeKeyDown')
      ) {
        return;
      }
      onClose();
    }}
    maxWidth="sm"
    fullWidth
    data-cy={dataCy}
  >
    <DialogTitle>{title}</DialogTitle>
    {children}
  </Dialog>
);
