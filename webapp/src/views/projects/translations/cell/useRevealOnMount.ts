import { RefObject, useEffect } from 'react';

export const useRevealOnMount = (ref: RefObject<HTMLElement>) => {
  useEffect(() => {
    const controller = new AbortController();
    const { signal } = controller;

    const reveal = () => {
      controller.abort();
      const rect = ref.current?.getBoundingClientRect();
      if (rect && (rect.top < 0 || rect.bottom > window.innerHeight)) {
        ref.current?.scrollIntoView({ block: 'nearest', behavior: 'smooth' });
      }
    };

    // Waits for the cell's own smooth centering, scrolling earlier would cancel it.
    // scrollend doesn't fire when there was nothing to center, hence the timeout.
    const timeout = setTimeout(reveal, 1000);
    signal.addEventListener('abort', () => clearTimeout(timeout));
    window.addEventListener('scrollend', reveal, { signal });

    const cancel = () => controller.abort();
    ['wheel', 'touchmove', 'keydown', 'pointerdown'].forEach((event) =>
      window.addEventListener(event, cancel, { signal, passive: true })
    );

    return cancel;
  }, []);
};
