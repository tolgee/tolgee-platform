import { useState } from 'react';
import {
  Alert,
  Button,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  FormControl,
  FormControlLabel,
  FormLabel,
  Radio,
  RadioGroup,
  Typography,
} from '@mui/material';
import { T } from '@tolgee/react';

import LoadingButton from 'tg.component/common/form/LoadingButton';
import { useApiMutation } from 'tg.service/http/useQueryApi';
import { components } from 'tg.service/apiSchema.generated';
import { useDateFormatter } from 'tg.hooks/useLocale';
import { AppCredentialsDisclosure } from 'tg.component/apps/AppCredentialsDisclosure';
import { OWNED_APPS_PREFIX } from 'tg.views/organizations/apps/ownedApps/ownedAppsConstants';

type AppSecretRotationModel = components['schemas']['AppSecretRotationModel'];

type Props = {
  organizationId: number;
  appId: number;
  appName: string;
  onClose: () => void;
};

const DAY = 86400;
const WEEK = 604800;

export const ClientSecretRotationDialog = ({
  organizationId,
  appId,
  appName,
  onClose,
}: Props) => {
  const formatDate = useDateFormatter();
  const [graceSeconds, setGraceSeconds] = useState(DAY);
  const [result, setResult] = useState<AppSecretRotationModel | null>(null);
  const [capReached, setCapReached] = useState(false);

  const rotateMutation = useApiMutation({
    url: '/v2/organizations/{organizationId}/owned-apps/{appId}/secrets/rotate',
    method: 'post',
    invalidatePrefix: OWNED_APPS_PREFIX,
  });

  const handleRotate = () =>
    rotateMutation.mutate(
      {
        path: { organizationId, appId },
        content: { 'application/json': { graceSeconds } },
      },
      {
        onSuccess: (data) => setResult(data),
        onError: (error) => {
          if (error.code === 'app_too_many_live_secrets') {
            setCapReached(true);
            return;
          }
          error.handleError?.();
        },
      }
    );

  const delivered = result?.delivery?.delivered === true;
  const previousExpiry = result?.previousExpiresAt
    ? formatDate(result.previousExpiresAt, {
        dateStyle: 'medium',
        timeStyle: 'short',
      })
    : '';
  const dismissLocked =
    rotateMutation.isLoading || (result != null && !delivered);

  return (
    <Dialog
      open
      onClose={(_, reason) => {
        if (
          dismissLocked &&
          (reason === 'backdropClick' || reason === 'escapeKeyDown')
        ) {
          return;
        }
        onClose();
      }}
      maxWidth="sm"
      fullWidth
      data-cy="client-secret-rotation-dialog"
    >
      <DialogTitle>
        <T
          keyName="client_secret_rotation_title"
          defaultValue="Rotate client secret"
        />
      </DialogTitle>
      <DialogContent>
        {result ? (
          <>
            {result.previousExpiresAt &&
              (delivered ? (
                <Alert
                  severity="success"
                  sx={{ mb: 2 }}
                  data-cy="client-secret-rotation-outcome"
                  data-cy-delivered="true"
                >
                  <T
                    keyName="client_secret_rotation_outcome_delivered"
                    defaultValue="The new secret was delivered to {name} and is shown here once in case you keep your own record. The previous secret keeps working until {date}; revoke it from the list once you have confirmed the app switched."
                    params={{ name: appName, date: previousExpiry }}
                  />
                </Alert>
              ) : (
                <Alert
                  severity="info"
                  sx={{ mb: 2 }}
                  data-cy="client-secret-rotation-outcome"
                  data-cy-delivered="false"
                >
                  <T
                    keyName="client_secret_rotation_outcome_grace"
                    defaultValue="The app didn't accept the new secret automatically, so copy it into your app by hand. The previous secret keeps working until {date}, then stops on its own."
                    params={{ date: previousExpiry }}
                  />
                </Alert>
              ))}
            <AppCredentialsDisclosure
              clientSecret={result.secret?.secret}
              delivery={result.delivery}
              hideStatusBanner={Boolean(result.previousExpiresAt)}
              dataCy="client-secret-rotation-new"
            />
          </>
        ) : (
          <>
            <Typography variant="body2" color="text.secondary" mb={2}>
              <T
                keyName="client_secret_rotation_intro"
                defaultValue="A new secret is created and delivered to {name} over the lifecycle channel. The old secret keeps working for the window below, then stops on its own. You can also revoke it from the list earlier, once you have confirmed the app switched."
                params={{ name: appName }}
              />
            </Typography>
            {capReached && (
              <Alert
                severity="warning"
                sx={{ mb: 2 }}
                data-cy="client-secret-rotation-cap-warning"
              >
                <T
                  keyName="client_secret_rotation_cap_reached"
                  defaultValue="The app already has the maximum number of active secrets. Revoke one from the list first, then rotate."
                />
              </Alert>
            )}
            <FormControl>
              <FormLabel sx={{ mb: 0.5 }}>
                <T
                  keyName="client_secret_rotation_grace_label"
                  defaultValue="Keep the old secret working for"
                />
              </FormLabel>
              <RadioGroup
                value={String(graceSeconds)}
                onChange={(e) => setGraceSeconds(Number(e.target.value))}
              >
                <FormControlLabel
                  value={String(DAY)}
                  control={<Radio data-cy="client-secret-rotation-grace-day" />}
                  label={
                    <T
                      keyName="client_secret_rotation_grace_day"
                      defaultValue="24 hours"
                    />
                  }
                />
                <FormControlLabel
                  value={String(WEEK)}
                  control={
                    <Radio data-cy="client-secret-rotation-grace-week" />
                  }
                  label={
                    <T
                      keyName="client_secret_rotation_grace_week"
                      defaultValue="7 days"
                    />
                  }
                />
              </RadioGroup>
            </FormControl>
          </>
        )}
      </DialogContent>
      <DialogActions>
        {result ? (
          <Button
            data-cy="client-secret-rotation-close"
            variant="contained"
            color="primary"
            onClick={onClose}
          >
            <T keyName="global_close_button" defaultValue="Close" />
          </Button>
        ) : (
          <>
            <Button
              data-cy="client-secret-rotation-cancel"
              disabled={rotateMutation.isLoading}
              onClick={onClose}
            >
              <T keyName="global_cancel_button" defaultValue="Cancel" />
            </Button>
            <LoadingButton
              data-cy="client-secret-rotation-rotate"
              variant="contained"
              color="primary"
              loading={rotateMutation.isLoading}
              onClick={handleRotate}
            >
              <T
                keyName="client_secret_rotation_rotate_button"
                defaultValue="Rotate now"
              />
            </LoadingButton>
          </>
        )}
      </DialogActions>
    </Dialog>
  );
};
