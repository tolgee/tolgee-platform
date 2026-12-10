import { act } from 'react';
import { createRoot, Root } from 'react-dom/client';

import { useNoMuiDialogForAWhile } from 'tg.hooks/useNoMuiDialogForAWhile';

const GRACE_MS = 300;

describe('useNoMuiDialogForAWhile', () => {
  let root: Root | undefined;
  let result: boolean;
  const dialogs: HTMLElement[] = [];

  const Harness = ({ enabled }: { enabled: boolean }) => {
    result = useNoMuiDialogForAWhile({ enabled });
    return null;
  };

  const render = (enabled: boolean) => {
    root = root ?? createRoot(document.createElement('div'));
    act(() => root!.render(<Harness enabled={enabled} />));
  };

  const openDialog = async () => {
    const dialog = document.createElement('div');
    dialog.className = 'MuiDialog-root';
    dialogs.push(dialog);
    await act(async () => {
      document.body.appendChild(dialog);
    });
  };

  const closeDialog = async () => {
    await act(async () => {
      dialogs.pop()!.remove();
    });
  };

  const wait = (ms: number) => act(() => vi.advanceTimersByTimeAsync(ms));

  beforeAll(() => {
    (globalThis as any).IS_REACT_ACT_ENVIRONMENT = true;
  });

  beforeEach(() => {
    vi.useFakeTimers();
  });

  afterEach(() => {
    act(() => root?.unmount());
    root = undefined;
    dialogs.splice(0).forEach((dialog) => dialog.remove());
    vi.useRealTimers();
  });

  it('is false while disabled, even with no dialog on the screen', async () => {
    render(false);
    await wait(GRACE_MS * 2);
    expect(result).toBe(false);
  });

  it('turns true only after the grace time without a dialog', async () => {
    render(true);
    expect(result).toBe(false);
    await wait(GRACE_MS - 1);
    expect(result).toBe(false);
    await wait(1);
    expect(result).toBe(true);
  });

  it('stays false while a dialog is on the screen and for the grace time after it left', async () => {
    await openDialog();
    render(true);
    await wait(GRACE_MS * 2);
    expect(result).toBe(false);

    await closeDialog();
    await wait(GRACE_MS - 1);
    expect(result).toBe(false);
    await wait(1);
    expect(result).toBe(true);
  });

  it('starts the grace time again when a dialog opens within it', async () => {
    render(true);
    await wait(GRACE_MS - 1);
    await openDialog();
    await wait(GRACE_MS);
    expect(result).toBe(false);
  });

  it('turns false again when a dialog opens', async () => {
    render(true);
    await wait(GRACE_MS);
    expect(result).toBe(true);

    await openDialog();
    expect(result).toBe(false);
  });

  it('does not carry the result over a disabled period', async () => {
    render(true);
    await wait(GRACE_MS);
    render(false);
    expect(result).toBe(false);
    render(true);
    expect(result).toBe(false);
  });
});
