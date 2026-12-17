import { HomeLine } from '@untitled-ui/icons-react';
import { useTranslate } from '@tolgee/react';
import { Redirect } from 'react-router-dom';

import { BaseView } from 'tg.component/layout/BaseView';
import { DashboardPage } from 'tg.component/layout/DashboardPage';
import { LINKS } from 'tg.constants/links';
import { usePreferredOrganization } from 'tg.globalContext/helpers';

import { AssistantChat } from 'tg.ee.module/assistant/AssistantChat';
import { useAssistantInfo } from 'tg.ee.module/assistant/useAssistantInfo';

export const AssistantView = () => {
  const { t } = useTranslate();
  const { preferredOrganization, isFetching } = usePreferredOrganization();
  const info = useAssistantInfo(preferredOrganization?.id);
  const loading = info.isLoading || (!preferredOrganization && isFetching);

  if (!loading && !info.data?.enabled) {
    return <Redirect to={LINKS.ROOT.build()} />;
  }

  return (
    <DashboardPage>
      <BaseView
        windowTitle={t('assistant_title', 'AI assistant')}
        loading={loading}
        maxWidth="max"
        navigation={[
          [
            null,
            LINKS.ROOT.build(),
            <HomeLine key={0} width={20} height={20} />,
          ],
          [t('assistant_title', 'AI assistant'), LINKS.ASSISTANT.build()],
        ]}
      >
        {info.data && preferredOrganization && (
          <AssistantChat
            key={preferredOrganization.id}
            organizationId={preferredOrganization.id}
            info={info.data}
          />
        )}
      </BaseView>
    </DashboardPage>
  );
};
