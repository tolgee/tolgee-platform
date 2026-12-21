import { useEffect, useState } from 'react';

const MUI_DIALOG_SELECTOR = '.MuiDialog-root';
const NEXT_DIALOG_GRACE_MS = 300;

// Sees only dialogs built on MUI's Dialog: it relies on its class name and on its portal in the body.
export const useNoMuiDialogForAWhile = ({ enabled }: { enabled: boolean }) => {
  const [noDialogForAWhile, setNoDialogForAWhile] = useState(false);

  useEffect(() => {
    if (!enabled) return;
    let graceTimer: ReturnType<typeof setTimeout> | undefined;

    const check = () => {
      clearTimeout(graceTimer);
      if (document.querySelector(MUI_DIALOG_SELECTOR)) {
        setNoDialogForAWhile(false);
        return;
      }
      graceTimer = setTimeout(
        () => setNoDialogForAWhile(true),
        NEXT_DIALOG_GRACE_MS
      );
    };

    const observer = new MutationObserver(check);
    observer.observe(document.body, { childList: true });
    check();

    return () => {
      observer.disconnect();
      clearTimeout(graceTimer);
      setNoDialogForAWhile(false);
    };
  }, [enabled]);

  return enabled && noDialogForAWhile;
};
