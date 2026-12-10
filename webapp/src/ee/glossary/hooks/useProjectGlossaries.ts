import { useApiQuery } from 'tg.service/http/useQueryApi';
import { useEnabledFeatures } from 'tg.globalContext/helpers';

type Props = {
  projectId: number;
};

export const useProjectGlossaries = ({ projectId }: Props) => {
  const { isEnabled } = useEnabledFeatures();
  const glossaryFeatureEnabled = isEnabled('GLOSSARY');
  const query = useApiQuery({
    url: '/v2/projects/{projectId}/glossaries',
    method: 'get',
    path: { projectId },
    options: {
      enabled: glossaryFeatureEnabled,
      keepPreviousData: true,
      staleTime: 60_000,
      noGlobalLoading: true,
    },
  });

  if (!glossaryFeatureEnabled) {
    return {
      data: [],
      isLoading: false,
    };
  }

  return {
    data: query.data?._embedded?.glossaries,
    isLoading: query.isLoading,
  };
};
