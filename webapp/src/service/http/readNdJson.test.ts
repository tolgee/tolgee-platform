import { readNdJson } from 'tg.service/http/readNdJson';

const streamOf = (chunks: Uint8Array[]) =>
  new ReadableStream<Uint8Array>({
    start(controller) {
      chunks.forEach((chunk) => controller.enqueue(chunk));
      controller.close();
    },
  }).getReader();

describe('readNdJson', () => {
  it('emits each line once, also when split mid-line or unterminated', async () => {
    const bytes = new TextEncoder().encode(
      '{"type":"text","text":"Société"}\n{"type":"done"}'
    );
    const split = 20;
    const items: unknown[] = [];

    await readNdJson(
      streamOf([bytes.slice(0, split), bytes.slice(split)]),
      (item) => items.push(item)
    );

    expect(items).toEqual([
      { type: 'text', text: 'Société' },
      { type: 'done' },
    ]);
  });
});
