import { useEffect, useRef } from 'react';

const BOTTOM_TOLERANCE_PX = 40;

export const useFollowBottom = (messages: unknown[]) => {
  const bottomRef = useRef<HTMLDivElement>(null);
  const atBottomRef = useRef(true);
  const messageCountRef = useRef(0);

  useEffect(() => {
    const onScroll = () => {
      const top = bottomRef.current?.getBoundingClientRect().top;
      atBottomRef.current =
        top === undefined || top <= window.innerHeight + BOTTOM_TOLERANCE_PX;
    };
    document.addEventListener('scroll', onScroll, true);
    return () => document.removeEventListener('scroll', onScroll, true);
  }, []);

  useEffect(() => {
    const added = messages.length !== messageCountRef.current;
    messageCountRef.current = messages.length;
    if (!added && !atBottomRef.current) {
      return;
    }
    const frame = requestAnimationFrame(() =>
      bottomRef.current?.scrollIntoView({ block: 'end' })
    );
    return () => cancelAnimationFrame(frame);
  }, [messages]);

  return bottomRef;
};
