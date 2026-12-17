export async function readNdJson<T>(
  reader: ReadableStreamDefaultReader<Uint8Array>,
  onItem: (item: T) => void
): Promise<void> {
  const decoder = new TextDecoder();
  let buffer = '';
  const flush = (lines: string[]) =>
    lines.filter(Boolean).forEach((line) => onItem(JSON.parse(line)));
  let chunk = await reader.read();
  while (!chunk.done) {
    buffer += decoder.decode(chunk.value, { stream: true });
    const lines = buffer.split('\n');
    buffer = lines.pop()!;
    flush(lines);
    chunk = await reader.read();
  }
  flush([buffer + decoder.decode()]);
}
