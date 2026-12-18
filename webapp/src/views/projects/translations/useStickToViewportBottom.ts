import { RefObject, useEffect } from 'react';

/**
 * Keeps `elementRef` (placed at the bottom of `containerRef`) visible at the
 * bottom of the window while the container is taller than the visible area.
 * It never moves the element above the top of its container.
 *
 * CSS `position: sticky` can't do this here, because in the table view the
 * rows sit inside a horizontally scrolling box, which becomes the sticky
 * reference instead of the window.
 *
 * The scroll listener only runs while the container is on screen.
 */
export const useStickToViewportBottom = (
  containerRef: RefObject<HTMLElement>,
  elementRef: RefObject<HTMLElement>
) => {
  useEffect(() => {
    const container = containerRef.current;
    const element = elementRef.current;
    if (!container || !element) {
      return;
    }

    let frame: number | undefined;
    let listening = false;
    let lastShift = 0;

    const update = () => {
      frame = undefined;
      const rect = container.getBoundingClientRect();
      const overflow = rect.bottom - window.innerHeight;
      const maxShift = Math.max(0, rect.height - element.offsetHeight);
      const shift = Math.min(Math.max(overflow, 0), maxShift);
      if (shift !== lastShift) {
        lastShift = shift;
        element.style.transform = shift ? `translateY(${-shift}px)` : '';
      }
    };

    const scheduleUpdate = () => {
      if (frame === undefined) {
        frame = requestAnimationFrame(update);
      }
    };

    const startListening = () => {
      if (!listening) {
        listening = true;
        // capture: also catch scrolling of any scrollable ancestor
        window.addEventListener('scroll', scheduleUpdate, {
          capture: true,
          passive: true,
        });
        window.addEventListener('resize', scheduleUpdate, { passive: true });
      }
      scheduleUpdate();
    };

    const stopListening = () => {
      if (listening) {
        listening = false;
        window.removeEventListener('scroll', scheduleUpdate, {
          capture: true,
        });
        window.removeEventListener('resize', scheduleUpdate);
      }
    };

    const intersectionObserver = new IntersectionObserver(([entry]) => {
      if (entry.isIntersecting) {
        startListening();
      } else {
        stopListening();
      }
    });
    intersectionObserver.observe(container);

    // the cell can grow or shrink without scrolling (e.g. editing, resizing)
    const resizeObserver = new ResizeObserver(() => {
      if (listening) {
        scheduleUpdate();
      }
    });
    resizeObserver.observe(container);

    return () => {
      intersectionObserver.disconnect();
      resizeObserver.disconnect();
      stopListening();
      if (frame !== undefined) {
        cancelAnimationFrame(frame);
      }
      element.style.transform = '';
    };
  }, [containerRef, elementRef]);
};
