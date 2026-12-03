import { useEffect, useState } from 'react';

const DIALOG_SELECTOR = '.MuiDialog-root';
const SETTLE_MS = 300;

/**
 * True while any dialog of the app is on the screen, and for a short while after the last one left,
 * so a dialog that the just finished operation is about to open is not missed.
 */
export const useOtherDialogOpen = (watching: boolean) => {
  const [open, setOpen] = useState(true);

  useEffect(() => {
    if (!watching) {
      setOpen(true);
      return;
    }
    let settleTimer: ReturnType<typeof setTimeout> | undefined;

    const check = () => {
      clearTimeout(settleTimer);
      if (document.querySelector(DIALOG_SELECTOR)) {
        setOpen(true);
        return;
      }
      settleTimer = setTimeout(() => setOpen(false), SETTLE_MS);
    };

    const observer = new MutationObserver(check);
    observer.observe(document.body, { childList: true });
    check();

    return () => {
      observer.disconnect();
      clearTimeout(settleTimer);
    };
  }, [watching]);

  return open;
};
