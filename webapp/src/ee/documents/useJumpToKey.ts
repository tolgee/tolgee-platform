import { useEffect, useState } from 'react';

import {
  useTranslationsActions,
  useTranslationsSelector,
} from 'tg.views/projects/translations/context/TranslationsContext';

export const useJumpToKey = (language: string | undefined) => {
  const translations = useTranslationsSelector((c) => c.translations);
  const reactList = useTranslationsSelector((c) => c.reactList);
  const hasMoreToFetch = useTranslationsSelector((c) => c.hasMoreToFetch);
  const { setEdit, fetchMore } = useTranslationsActions();
  const [pendingKeyId, setPendingKeyId] = useState<number>();

  useEffect(() => {
    if (pendingKeyId === undefined || !translations) return;
    const index = translations.findIndex((k) => k.keyId === pendingKeyId);
    if (index === -1) {
      if (hasMoreToFetch) fetchMore();
      else setPendingKeyId(undefined);
      return;
    }
    setPendingKeyId(undefined);
    reactList?.scrollAround(index);
    // the row registers its editor element only after the list renders it
    setTimeout(() => setEdit({ keyId: pendingKeyId, language }));
  }, [pendingKeyId, translations]);

  return setPendingKeyId;
};
