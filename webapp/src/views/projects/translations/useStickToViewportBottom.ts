import { RefObject, useEffect } from 'react';

/**
 * Keeps `elementRef` (placed at the bottom of `containerRef`) visible at the
 * bottom of the window while the container is taller than the window.
 * Containers that fit in the window are left alone, even when the window
 * bottom cuts them. It never moves the element above the top of its container.
 *
 * CSS `position: sticky` can't do this here, because in the table view the
 * rows sit inside a horizontally scrolling box, which becomes the sticky
 * reference instead of the window.
 *
 * The scroll listener only runs while the container is on screen.
 *
 * Not covered: fixed bars at the bottom of the window (e.g. the batch
 * operations bar) can still cover the element.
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
      // synchronously, so an offset left from before the container went
      // off screen is never painted outside of it
      update();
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

    const scheduleUpdate = () => {
      if (frame === undefined) {
        frame = requestAnimationFrame(update);
      }
    };

    const update = () => {
      if (frame !== undefined) {
        cancelAnimationFrame(frame);
        frame = undefined;
      }
      const shift = computeShift();
      if (shift !== lastShift) {
        lastShift = shift;
        element.style.transform = shift ? `translateY(${-shift}px)` : '';
      }
    };

    const computeShift = () => {
      const rect = container.getBoundingClientRect();
      if (rect.height <= window.innerHeight) {
        return 0;
      }
      const overflow = rect.bottom - window.innerHeight;
      // the element's untransformed distance from the container top, so any
      // padding below the element is respected too
      const maxShift = Math.max(
        0,
        element.getBoundingClientRect().top - rect.top + lastShift
      );
      return Math.min(Math.max(overflow, 0), maxShift);
    };

    const intersectionObserver = new IntersectionObserver((entries) => {
      // one callback can carry several entries for the container (e.g. "not
      // visible" then "visible" on first layout): the last one is current
      if (entries[entries.length - 1].isIntersecting) {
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
