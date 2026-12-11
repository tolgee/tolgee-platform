import { Box, IconButton, Tooltip, styled } from '@mui/material';
import { RefreshCcw01, Trash01 } from '@untitled-ui/icons-react';
import { T } from '@tolgee/react';

import { components } from 'tg.service/apiSchema.generated';
import { getDashboardPages } from 'tg.component/apps/appModules';
import { AppSummary } from 'tg.component/apps/AppSummary';
import { AppChips } from 'tg.component/apps/AppChips';
import { AppScopeChips } from 'tg.component/apps/AppScopeChips';
import { AppIcon } from 'tg.component/apps/AppIcon';

type AppInstallModel = components['schemas']['AppInstallModel'];

const StyledItem = styled('div')`
  display: flex;
  justify-content: space-between;
  align-items: center;
  border-top: 1px solid ${({ theme }) => theme.palette.divider};
  padding: ${({ theme }) => theme.spacing(1.75, 2.5)};
  gap: ${({ theme }) => theme.spacing(2)};
`;

const StyledItemMeta = styled('div')`
  display: grid;
  gap: ${({ theme }) => theme.spacing(0.75)};
  min-width: 0;
`;

type Props = {
  item: AppInstallModel;
  onRefresh: () => void;
  onRemove: () => void;
  removeDisabled: boolean;
};

export const InstalledAppListItem = ({
  item,
  onRefresh,
  onRemove,
  removeDisabled,
}: Props) => (
  <StyledItem
    data-cy="organization-installed-apps-item"
    data-cy-app-id={item.appId}
  >
    <StyledItemMeta>
      <AppSummary
        name={item.name}
        version={item.version}
        url={item.manifestUrl}
        icon={item.icon}
        appId={item.appId}
      />
      <AppChips
        items={getDashboardPages(item).map((page) => ({
          id: page.moduleKey,
          label: (
            <>
              <AppIcon icon={page.icon} size={14} />
              {page.title}
            </>
          ),
        }))}
        dataCy="organization-installed-apps-item-modules"
        label={
          <T keyName="installed_apps_pages_chips_label" defaultValue="Pages" />
        }
        tooltip={
          <T
            keyName="installed_apps_pages_chips_tooltip"
            defaultValue="Pages this app adds to the project menu of every project it is enabled for."
          />
        }
        emptyLabel={
          <T
            keyName="installed_apps_pages_chips_empty"
            defaultValue="Adds no pages"
          />
        }
      />
      <AppScopeChips
        scopes={item.scopes}
        variant="outlined"
        dataCy="organization-installed-apps-item-scopes"
        label={
          <T
            keyName="installed_apps_scopes_chips_label"
            defaultValue="Permissions"
          />
        }
        tooltip={
          <T
            keyName="installed_apps_scopes_chips_tooltip"
            defaultValue="Permissions the app was granted when it was installed. They apply in every project the app is enabled for."
          />
        }
        emptyLabel={
          <T
            keyName="installed_apps_scopes_chips_empty"
            defaultValue="No permissions granted"
          />
        }
      />
      {item.pendingScopes.length > 0 && (
        <AppScopeChips
          scopes={item.pendingScopes}
          color="warning"
          dataCy="organization-installed-apps-item-pending-scopes"
          label={
            <T
              keyName="installed_apps_pending_scopes_chips_label"
              defaultValue="Requested, not granted"
            />
          }
          tooltip={
            <T
              keyName="installed_apps_pending_scopes_chips_tooltip"
              defaultValue="The app's manifest now requests these permissions. Refresh the app to review and approve them."
            />
          }
        />
      )}
    </StyledItemMeta>
    <Box display="flex" gap={1}>
      <Tooltip
        title={
          <T
            keyName="installed_apps_refresh_tooltip"
            defaultValue="Refresh manifest"
          />
        }
      >
        <IconButton
          data-cy="organization-installed-apps-item-refresh"
          onClick={onRefresh}
        >
          <RefreshCcw01 />
        </IconButton>
      </Tooltip>
      <Tooltip
        title={
          <T
            keyName="installed_apps_remove_tooltip"
            defaultValue="Remove app"
          />
        }
      >
        <IconButton
          data-cy="organization-installed-apps-item-remove"
          onClick={onRemove}
          disabled={removeDisabled}
        >
          <Trash01 />
        </IconButton>
      </Tooltip>
    </Box>
  </StyledItem>
);
