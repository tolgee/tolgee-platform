import { Box, Link, Typography } from '@mui/material';
import { T } from '@tolgee/react';
import { InfoCircle } from '@untitled-ui/icons-react';

import { useConfig } from 'tg.globalContext/helpers';
import { useProject } from 'tg.hooks/useProject';
import { useBillingApiQuery } from 'tg.service/http/useQueryApi';

export const CommunityOssFreePlanNote = () => {
  const project = useProject();
  const config = useConfig();
  const canSeePlan =
    config.billing.enabled &&
    project.organizationRole === 'OWNER' &&
    project.organizationOwner !== undefined;
  const subscriptionLoadable = useBillingApiQuery({
    url: '/v2/organizations/{organizationId}/billing/subscription',
    method: 'get',
    path: { organizationId: project.organizationOwner?.id ?? 0 },
    options: {
      enabled: canSeePlan,
      retry: false,
    },
    fetchOptions: {
      disableAutoErrorHandle: true,
    },
  });

  const plan = subscriptionLoadable.data?.plan;
  if (!canSeePlan || !plan?.free || plan.nonCommercial) {
    return null;
  }

  return (
    <Box
      mt={2}
      display="flex"
      alignItems="center"
      gap={1}
      color="text.secondary"
      data-cy="project-settings-community-oss-note"
    >
      <InfoCircle width={16} height={16} style={{ flexShrink: 0 }} />
      <Typography variant="body2">
        <T
          keyName="community_settings_oss_free_plan"
          defaultValue="Open source and non-commercial? Tolgee offers a free Optimise plan. Email <link>sales@tolgee.io</link> with a link to your project."
          params={{
            link: (
              <Link
                href="mailto:sales@tolgee.io"
                data-cy="project-settings-community-oss-note-link"
              />
            ),
          }}
        />
      </Typography>
    </Box>
  );
};
