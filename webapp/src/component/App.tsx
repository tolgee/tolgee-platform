import React, { FC, Suspense, useEffect, useState } from 'react';
import { Helmet } from 'react-helmet';
import { useTheme } from '@mui/material';
import { GlobalError } from '../error/GlobalError';
import ConfirmationDialog from './common/ConfirmationDialog';
import { FullPageLoading } from 'tg.component/common/FullPageLoading';
import { RootRouter } from './RootRouter';
import { MandatoryDataProvider } from './MandatoryDataProvider';
import { SensitiveOperationAuthDialog } from './SensitiveOperationAuthDialog';
import { PasskeysReviewDialog } from 'tg.views/userSettings/accountSecurity/passkeys/PasskeysReviewDialog';
import { PasskeyPrompt } from 'tg.views/userSettings/accountSecurity/passkeys/PasskeyPrompt';
import { Ga4Tag } from './Ga4Tag';
import { useGlobalContext } from 'tg.globalContext/GlobalContext';
import { globalContext } from 'tg.globalContext/globalActions';
import { GlobalLimitPopover } from 'tg.ee';

const GlobalConfirmation = () => {
  const state = useGlobalContext((c) => c.confirmationDialog);

  const [wasDisplayed, setWasDisplayed] = useState(false);

  const onCancel = () => {
    state?.onCancel?.();
    globalContext.actions?.closeConfirmation();
  };

  const onConfirm = () => {
    state?.onConfirm?.();
    globalContext.actions?.closeConfirmation();
  };

  useEffect(() => {
    setWasDisplayed(wasDisplayed || !!state);
  }, [!state]);

  if (!wasDisplayed) {
    return null;
  }

  return (
    <ConfirmationDialog
      open={!!state}
      {...state}
      onCancel={onCancel}
      onConfirm={onConfirm}
    />
  );
};

const Head: FC<React.PropsWithChildren<unknown>> = () => {
  const theme = useTheme();

  return (
    <Helmet>
      <meta name="theme-color" content={theme.palette.navbar.background} />
    </Helmet>
  );
};
export class App extends React.Component {
  componentDidCatch(error: Error, errorInfo: React.ErrorInfo): void {
    globalContext.actions?.setGlobalError(error as GlobalError);
    throw error;
  }

  render() {
    return (
      <>
        <Head />
        <MandatoryDataProvider>
          <SensitiveOperationAuthDialog />
          <PasskeysReviewDialog />
          <PasskeyPrompt />
          <Ga4Tag />
          {/* Must stay below BrowserRouter: when a boundary above it suspends,
              react-router 5 loses its popstate listener and Back/Forward stop rendering. */}
          <Suspense fallback={<FullPageLoading />}>
            <RootRouter />
          </Suspense>
          <GlobalConfirmation />
          <GlobalLimitPopover />
        </MandatoryDataProvider>
      </>
    );
  }
}
