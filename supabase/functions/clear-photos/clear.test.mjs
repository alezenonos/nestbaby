// Run with: node --test supabase/functions/clear-photos/clear.test.mjs
import assert from "node:assert/strict";
import { test } from "node:test";
import { clearPhotos } from "./clear.mjs";

/** A store that removes at most `perCall` of the files it is given, and stops when `broken`. */
function store(files, { perCall = 1000, broken = false } = {}) {
  const left = [...files];
  let asked = 0;
  return {
    left,
    asked: () => asked,
    toClear: async () => {
      asked++;
      return left.slice(0, 2);
    },
    remove: async (names) => (broken ? 0 : names.slice(0, perCall).map((n) => left.splice(left.indexOf(n), 1)).length),
  };
}

test("C4 removes every file it is told to, batch after batch", async () => {
  const photos = store(["a/1/full", "a/1/small", "a/2/full", "a/2/small", "a/3/full"]);
  assert.equal(await clearPhotos(photos.toClear, photos.remove), 5);
  assert.deepEqual(photos.left, []);
});

test("nothing to clear asks the store for nothing", async () => {
  const removed = await clearPhotos(async () => [], () => assert.fail("asked to remove nothing"));
  assert.equal(removed, 0);
});

test("files that are only partly removed are tried again", async () => {
  const photos = store(["a/1/full", "a/1/small"], { perCall: 1 });
  assert.equal(await clearPhotos(photos.toClear, photos.remove), 2);
});

test("C4 a store that removes nothing is a failure, not a success", async () => {
  const photos = store(["a/1/full"], { broken: true });
  await assert.rejects(clearPhotos(photos.toClear, photos.remove), /removed none/);
});

test("one run ends, and the next hour goes on", async () => {
  const photos = store(Array.from({ length: 50 }, (_, i) => `a/${i}/full`));
  assert.equal(await clearPhotos(photos.toClear, photos.remove), 20);
  assert.equal(photos.asked(), 10);
});
