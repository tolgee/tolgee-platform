import { act } from 'react';
import { createRoot, Root } from 'react-dom/client';
import {
  afterEach,
  beforeAll,
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from 'vitest';
import {
  CHALLENGE_REFRESH_MARGIN_MS,
  usePrefetchedChallenge,
} from 'tg.component/security/passkeys/usePrefetchedChallenge';

const TIMEOUT_MS = 5 * 60 * 1000;
const USABLE_MS = TIMEOUT_MS - CHALLENGE_REFRESH_MARGIN_MS;

type Challenge = { id: number; options: { timeout: number } };

let fetchCount = 0;
let requests: {
  resolve: (value: Challenge) => void;
  reject: (e: unknown) => void;
}[] = [];
const fetchChallenge = vi.fn(
  () =>
    new Promise<Challenge>((resolve, reject) => {
      fetchCount++;
      requests.push({ resolve, reject });
    })
);

let root: Root | undefined;
let challenge: ReturnType<typeof usePrefetchedChallenge<Challenge>>;

function Probe({ enabled }: { enabled: boolean }) {
  challenge = usePrefetchedChallenge(fetchChallenge, enabled);
  return null;
}

function render(enabled = true) {
  root = createRoot(document.createElement('div'));
  act(() => root!.render(<Probe enabled={enabled} />));
}

async function resolveRequest(index: number, id = index + 1) {
  await act(async () => {
    requests[index].resolve({ id, options: { timeout: TIMEOUT_MS } });
  });
}

describe('usePrefetchedChallenge', () => {
  beforeAll(() => {
    (globalThis as any).IS_REACT_ACT_ENVIRONMENT = true;
  });

  beforeEach(() => {
    vi.useFakeTimers();
    fetchCount = 0;
    requests = [];
    fetchChallenge.mockClear();
  });

  afterEach(() => {
    act(() => root?.unmount());
    root = undefined;
    vi.useRealTimers();
  });

  it('fetches on mount and hands out the challenge while it is usable', async () => {
    render();
    expect(fetchCount).toEqual(1);
    expect(challenge.fresh()).toBeUndefined();

    await resolveRequest(0);
    expect(challenge.fresh()?.id).toEqual(1);
    expect(challenge.remainingMs()).toEqual(USABLE_MS);

    vi.setSystemTime(Date.now() + USABLE_MS - 1);
    expect(challenge.fresh()?.id).toEqual(1);

    vi.setSystemTime(Date.now() + 1);
    expect(challenge.fresh()).toBeUndefined();
  });

  it('does not fetch while disabled', () => {
    render(false);
    expect(fetchCount).toEqual(0);
  });

  it('refreshes the challenge before the server lifetime ends', async () => {
    render();
    await resolveRequest(0);

    act(() => {
      vi.advanceTimersByTime(USABLE_MS - 1);
    });
    expect(fetchCount).toEqual(1);
    act(() => {
      vi.advanceTimersByTime(1);
    });
    expect(fetchCount).toEqual(2);

    await resolveRequest(1);
    expect(challenge.fresh()?.id).toEqual(2);
  });

  it('keeps half of a short lifetime usable', async () => {
    render();
    await act(async () => {
      requests[0].resolve({ id: 1, options: { timeout: 60 * 1000 } });
    });
    expect(challenge.remainingMs()).toEqual(30 * 1000);
  });

  it('reuses the in-flight request', async () => {
    render();
    const first = challenge.obtain();
    const second = challenge.obtain();
    expect(fetchCount).toEqual(1);

    await resolveRequest(0);
    expect((await first).id).toEqual(1);
    expect((await second).id).toEqual(1);
    expect(fetchCount).toEqual(1);
  });

  it('ignores a response of a superseded request', async () => {
    render();
    let refetched: Promise<Challenge>;
    act(() => {
      refetched = challenge.refetch();
    });
    expect(fetchCount).toEqual(2);

    await resolveRequest(1, 2);
    await resolveRequest(0, 1);

    expect(challenge.fresh()?.id).toEqual(2);
    expect((await refetched!).id).toEqual(2);
  });

  it('stops refreshing when discarded', async () => {
    render();
    await resolveRequest(0);

    act(() => challenge.discard());
    expect(challenge.fresh()).toBeUndefined();
    act(() => {
      vi.advanceTimersByTime(TIMEOUT_MS);
    });
    expect(fetchCount).toEqual(1);
  });

  it('stops refreshing on unmount', async () => {
    render();
    await resolveRequest(0);

    act(() => root!.unmount());
    root = undefined;
    act(() => {
      vi.advanceTimersByTime(TIMEOUT_MS);
    });
    expect(fetchCount).toEqual(1);
  });
});
