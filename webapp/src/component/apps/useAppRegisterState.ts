import { useState } from 'react';

import { components } from 'tg.service/apiSchema.generated';

export type AppManifestPreviewModel =
  components['schemas']['AppManifestPreviewModel'];

export const useAppRegisterState = (
  onClose: () => void,
  initialManifestUrl = ''
) => {
  const [manifestUrl, setManifestUrl] = useState(initialManifestUrl);
  const [preview, setPreview] = useState<AppManifestPreviewModel | null>(null);

  return {
    manifestUrl,
    setManifestUrl,
    preview,
    setPreview,
    step: preview ? ('consent' as const) : ('url' as const),
    back: () => setPreview(null),
    close: () => {
      setManifestUrl('');
      setPreview(null);
      onClose();
    },
  };
};
