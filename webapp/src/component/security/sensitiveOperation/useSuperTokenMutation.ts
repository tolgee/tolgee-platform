import { useApiMutation } from 'tg.service/http/useQueryApi';

export function useSuperTokenMutation() {
  return useApiMutation({
    url: '/v2/user/generate-super-token',
    method: 'post',
    fetchOptions: {
      disableAutoErrorHandle: true,
    },
  });
}

export type SuperTokenMutation = ReturnType<typeof useSuperTokenMutation>;
