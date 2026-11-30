import type { CombinedMTResponse } from './useMTStreamed';

function combineLines(text: string): CombinedMTResponse {
  const messages = text
    .split('\n')
    .filter((item) => Boolean(item))
    .map((data) => JSON.parse(data));
  const result: CombinedMTResponse = {
    servicesTypes: [],
    result: {},
    baseBlank: false,
    promptId: undefined,
  };
  messages.forEach((message) => {
    if (message.servicesTypes) {
      result.servicesTypes = message.servicesTypes;
      result.baseBlank = message.baseBlank;
      result.promptId = message.promptId;
    }
    if (message.serviceType) {
      result.result[message.serviceType] = message;
    }
  });
  return result;
}

export async function readMtStream(
  reader: ReadableStreamDefaultReader<Uint8Array>,
  onProgress: (data: CombinedMTResponse) => void
): Promise<CombinedMTResponse> {
  const decoder = new TextDecoder();
  let text = '';
  let chunk = await reader.read();
  while (!chunk.done) {
    text += decoder.decode(chunk.value, { stream: true });
    onProgress(combineLines(text.slice(0, text.lastIndexOf('\n') + 1)));
    chunk = await reader.read();
  }
  return combineLines(text + decoder.decode());
}
