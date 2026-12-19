import { useEffect, useState } from 'react';
import { useTranslationsSelector } from '../context/TranslationsContext';

const OPEN_PANELS_KEY = '__tolgee_openPanels';
const OPEN_PANEL_EVENT = 'tolgee-open-tools-panel';

export const openToolsPanel = (id: string) => {
  window.dispatchEvent(new CustomEvent(OPEN_PANEL_EVENT, { detail: id }));
};

export const useOpenPanels = () => {
  const mode = useTranslationsSelector((c) => c?.cursor?.mode);
  const [openPanels, _setOpenPanels] = useState<string[]>(() => {
    let result;
    try {
      result = JSON.parse(localStorage.getItem(OPEN_PANELS_KEY) ?? '');
    } catch (e) {
      // pass
    }
    if (!Array.isArray(result)) {
      result = ['machine_translation', 'translation_memory'];
    }

    if (mode === 'comments' && !result.includes('comments')) {
      result.push('comments');
    }

    if (mode === 'qa_checks' && !result.includes('qa_checks')) {
      result.push('qa_checks');
    }
    return result;
  });

  useEffect(() => {
    const listener = (e: Event) => {
      const id = (e as CustomEvent<string>).detail;
      _setOpenPanels((panels) => {
        if (panels.includes(id)) {
          return panels;
        }
        const value = [...panels, id];
        localStorage.setItem(OPEN_PANELS_KEY, JSON.stringify(value));
        return value;
      });
    };
    window.addEventListener(OPEN_PANEL_EVENT, listener);
    return () => window.removeEventListener(OPEN_PANEL_EVENT, listener);
  }, []);

  function setOpenPanels(value: string[]) {
    _setOpenPanels(value);
    localStorage.setItem(OPEN_PANELS_KEY, JSON.stringify(value));
  }

  function togglePanelOpen(id: string) {
    if (openPanels.includes(id)) {
      setOpenPanels(openPanels.filter((i) => i !== id));
    } else {
      setOpenPanels([...openPanels, id]);
    }
  }

  return { openPanels, setOpenPanels, togglePanelOpen } as const;
};
