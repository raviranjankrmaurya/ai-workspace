/**
 * Incremental Server-Sent Events parser.
 *
 * Chunks arrive split at arbitrary byte boundaries, so incomplete frames stay buffered until the
 * terminating blank line shows up.
 */
export function createSseParser(onEvent) {
  let buffer = "";

  function dispatch(rawFrame) {
    let event = "message";
    const dataLines = [];
    for (const line of rawFrame.split("\n")) {
      if (line.startsWith("event:")) {
        event = line.slice(6).trim();
      } else if (line.startsWith("data:")) {
        dataLines.push(line.slice(5).replace(/^ /, ""));
      }
    }
    if (dataLines.length === 0) return;
    const payload = dataLines.join("\n");
    let parsed = payload;
    try {
      parsed = JSON.parse(payload);
    } catch {
      /* keep raw text */
    }
    onEvent(event, parsed);
  }

  return {
    push(chunk) {
      buffer += chunk;
      let separator = buffer.indexOf("\n\n");
      while (separator !== -1) {
        const frame = buffer.slice(0, separator);
        buffer = buffer.slice(separator + 2);
        if (frame.trim()) dispatch(frame);
        separator = buffer.indexOf("\n\n");
      }
    },
    flush() {
      if (buffer.trim()) dispatch(buffer);
      buffer = "";
    },
  };
}
