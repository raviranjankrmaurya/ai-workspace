import { test } from "node:test";
import assert from "node:assert/strict";
import { renderMarkdown, formatSources } from "../src/render.mjs";

process.env.NO_COLOR = "1";

test("renders headings, bullets and code fences", () => {
  const output = renderMarkdown("# Title\n- one\n- two\n```js\nconst a = 1;\n```");
  assert.match(output, /Title/);
  assert.match(output, /• one/);
  assert.match(output, /const a = 1;/);
});

test("formats sources with index numbers", () => {
  const output = formatSources([
    { index: 1, title: "Spring Boot 3.4", url: "https://spring.io/blog" },
  ]);
  assert.match(output, /\[1\] Spring Boot 3\.4/);
  assert.match(output, /https:\/\/spring\.io\/blog/);
});

test("returns an empty string when there are no sources", () => {
  assert.equal(formatSources([]), "");
});
