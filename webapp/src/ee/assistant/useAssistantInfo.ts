import { useConfig } from 'tg.globalContext/helpers';
import { useApiQuery } from 'tg.service/http/useQueryApi';

export const useAssistantInfo = (organizationId: number | undefined) => {
  const config = useConfig();
  return useApiQuery({
    url: '/v2/organizations/{organizationId}/assistant/info',
    method: 'get',
    path: { organizationId: organizationId! },
    options: {
      enabled: config.llm.enabled && organizationId !== undefined,
      retry: false,
    },
    // a non-member gets 403, which only means the assistant is not available to them
    fetchOptions: { disableAutoErrorHandle: true },
  });
};
