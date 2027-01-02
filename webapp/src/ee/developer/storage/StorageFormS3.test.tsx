import { act } from 'react';
import { createRoot, Root } from 'react-dom/client';
import { ThemeProvider } from '@mui/material';
import { getTheme } from '@tginternal/library/theme/getTheme';

import { StorageFormS3 } from 'tg.ee.module/developer/storage/StorageFormS3';

vi.mock('@tolgee/react', () => ({
  T: ({ keyName }: { keyName: string }) => keyName,
  useTranslate: () => ({ t: (key: string) => key }),
}));

const SAVED_STORAGE = {
  id: 1,
  name: 'S3',
  publicUrlPrefix: 'https://cdn.example.com',
  s3ContentStorageConfig: {
    bucketName: 'bucket',
    endpoint: 'https://s3.example.com',
    signingRegion: 'eu-central-1',
    path: '',
    publicRead: false,
  },
};

describe('StorageFormS3', () => {
  let container: HTMLDivElement;
  let root: Root;
  const onTest = vi.fn();
  const onSubmit = vi.fn();

  const input = (dataCy: string) =>
    container.querySelector<HTMLInputElement>(`[data-cy="${dataCy}"] input`)!;

  const type = async (dataCy: string, value: string) => {
    await act(async () => {
      const setValue = Object.getOwnPropertyDescriptor(
        HTMLInputElement.prototype,
        'value'
      )!.set!;
      setValue.call(input(dataCy), value);
      input(dataCy).dispatchEvent(new Event('input', { bubbles: true }));
    });
  };

  const click = async (dataCy: string) => {
    await act(async () => {
      container
        .querySelector<HTMLButtonElement>(`[data-cy="${dataCy}"]`)!
        .click();
    });
  };

  const render = async (data?: typeof SAVED_STORAGE) => {
    await act(async () => {
      root.render(
        <ThemeProvider theme={getTheme('light')}>
          <StorageFormS3
            data={data}
            onSubmit={onSubmit}
            isSubmitting={false}
            onTest={onTest}
            isTesting={false}
            onClose={() => {}}
          />
        </ThemeProvider>
      );
    });
  };

  beforeEach(() => {
    (globalThis as any).IS_REACT_ACT_ENVIRONMENT = true;
    vi.clearAllMocks();
    container = document.createElement('div');
    document.body.appendChild(container);
    root = createRoot(container);
  });

  afterEach(async () => {
    await act(async () => root.unmount());
    container.remove();
  });

  it('keeps the saved keys when the storage target stays the same', async () => {
    await render(SAVED_STORAGE);
    await type('storage-form-name', 'Renamed');
    expect(input('storage-form-s3-secret-key').placeholder).toBe(
      '<storage_form_keep_as_is>'
    );

    await click('storage-form-test');
    await click('storage-form-save');

    expect(onTest).toHaveBeenCalledOnce();
    expect(onSubmit).toHaveBeenCalledOnce();
  });

  it.each([
    ['storage-form-s3-endpoint'],
    ['storage-form-s3-bucket-name'],
    ['storage-form-s3-signing-region'],
  ])('asks for the keys again when %s changes', async (dataCy) => {
    await render(SAVED_STORAGE);
    await type(dataCy, 'changed');
    expect(input('storage-form-s3-access-key').placeholder).toBe('');
    expect(input('storage-form-s3-secret-key').placeholder).toBe('');

    await click('storage-form-test');
    await click('storage-form-save');
    expect(onTest).not.toHaveBeenCalled();
    expect(onSubmit).not.toHaveBeenCalled();

    await type('storage-form-s3-access-key', 'new-access-key');
    await type('storage-form-s3-secret-key', 'new-secret-key');
    await click('storage-form-test');
    expect(onTest).toHaveBeenCalledOnce();
  });

  it('marks the keys as required in an empty form for a new storage', async () => {
    await render();

    await click('storage-form-test');

    expect(
      input('storage-form-s3-access-key').getAttribute('aria-invalid')
    ).toBe('true');
    expect(
      input('storage-form-s3-secret-key').getAttribute('aria-invalid')
    ).toBe('true');
  });
});
