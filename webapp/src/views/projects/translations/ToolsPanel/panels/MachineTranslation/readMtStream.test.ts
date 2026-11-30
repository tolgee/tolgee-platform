import { readMtStream } from './readMtStream';

const streamOf = (chunks: Uint8Array[]) =>
  new ReadableStream<Uint8Array>({
    start(controller) {
      chunks.forEach((chunk) => controller.enqueue(chunk));
      controller.close();
    },
  }).getReader();

const body =
  [
    { servicesTypes: ['GOOGLE', 'DEEPL'], baseBlank: false },
    { serviceType: 'GOOGLE', result: { output: 'Société française' } },
    { serviceType: 'DEEPL', result: { output: 'Mise à jour' } },
  ]
    .map((message) => JSON.stringify(message))
    .join('\n') + '\n';

describe('readMtStream', () => {
  it('reads messages split in the middle of a line and of a character', async () => {
    const bytes = new TextEncoder().encode(body);
    const splitInsideLine = body.indexOf('Soci') + 2;
    const splitInsideChar =
      new TextEncoder().encode(
        body.slice(0, body.indexOf('é', splitInsideLine))
      ).length + 1;

    const progress: string[][] = [];
    const result = await readMtStream(
      streamOf([
        bytes.slice(0, splitInsideLine),
        bytes.slice(splitInsideLine, splitInsideChar),
        bytes.slice(splitInsideChar),
      ]),
      (data) => progress.push(Object.keys(data.result))
    );

    expect(result.servicesTypes).toEqual(['GOOGLE', 'DEEPL']);
    expect(result.result.GOOGLE?.result?.output).toBe('Société française');
    expect(result.result.DEEPL?.result?.output).toBe('Mise à jour');
    expect(progress).toEqual([[], [], ['GOOGLE', 'DEEPL']]);
  });
});
