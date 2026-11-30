import { useQuery, UseQueryResult } from 'react-query';
import { useState } from 'react';

import { paths } from 'tg.service/apiSchema.generated';
import { ApiError } from 'tg.service/http/ApiError';
import { apiSchemaHttpService } from 'tg.service/http/ApiSchemaHttpService';
import { QueryProps } from 'tg.service/http/useQueryApi';

import { readMtStream } from './readMtStream';

const URL =
  '/v2/projects/{projectId}/suggest/machine-translations-streaming' as const;
const METHOD = 'post';

type Url = typeof URL;
type Method = typeof METHOD;

type TypedData = QueryProps<Url, Method, paths>;

type ServiceOutput = {
  serviceType: string;
  promptId: number | undefined;
  result?: { output: string; contextDescription?: string };
  errorMessage: string | null;
  errorParams: string[] | undefined;
};

export type CombinedMTResponse = {
  servicesTypes: string[];
  result: Record<string, ServiceOutput | undefined>;
  baseBlank?: boolean;
  promptId: number | undefined;
};

export const useMTStreamed = (props: Omit<TypedData, 'url' | 'method'>) => {
  const { fetchOptions, options, ...request } = props;
  const queryKey = [URL, (request as any)?.path, (request as any)?.query];
  const [preData, setPreData] = useState<CombinedMTResponse>();

  const queryLoadable = useQuery<CombinedMTResponse, ApiError>(
    queryKey,
    async ({ signal }) => {
      const response = await apiSchemaHttpService.schemaRequestRaw<
        Url,
        Method,
        paths
      >(URL, METHOD, {
        signal,
        ...fetchOptions,
        disableAutoErrorHandle: true,
      })(request);
      const reader = response.body?.getReader();
      if (!reader) {
        throw new Error('Machine translation response has no body');
      }
      return readMtStream(reader, setPreData);
    },
    {
      ...(options as any),
      onSettled(data, error) {
        setPreData(undefined);
        options?.onSettled?.(data as any, error);
      },
    }
  );

  return {
    ...queryLoadable,
    data: queryLoadable.data ?? preData,
  } as UseQueryResult<CombinedMTResponse, ApiError>;
};
