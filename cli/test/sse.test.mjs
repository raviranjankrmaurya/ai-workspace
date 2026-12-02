import { test } from "node:test";
import assert from "node:assert/strict";
import { createSseParser } from "../src/sse.mjs";

test("parses events split across chunks", () => {
  const events = [];
  const parser = createSseParser((event, data) => events.push([event, data]));

  parser.push('event: delta\ndata: {"text":"Hel');
  parser.push('lo"}\n\nevent: done\ndata: {"finishReason":"stop"}\n\n');

  assert.deepEqual(events, [
    ["delta", { text: "Hello" }],
    ["done", { finishReason: "stop" }],
  ]);
});

test("keeps non-JSON payloads as raw text", () => {
  const events = [];
  const parser = createSseParser((event, data) => events.push([event, data]));
  parser.push("event: note\ndata: plain text\n\n");
  assert.deepEqual(events, [["note", "plain text"]]);
});

test("defaults the event name to message", () => {
  const events = [];
  const parser = createSseParser((event, data) => events.push([event, data]));
  parser.push('data: {"a":1}\n\n');
  assert.deepEqual(events, [["message", { a: 1 }]]);
});

test("flushes a trailing frame", () => {
  const events = [];
  const parser = createSseParser((event, data) => events.push([event, data]));
  parser.push('event: delta\ndata: {"text":"x"}');
  assert.equal(events.length, 0);
  parser.flush();
  assert.deepEqual(events, [["delta", { text: "x" }]]);
});
