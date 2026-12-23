/** The most batches in one run, so that a run ends well within the platform's time limit. */
const BATCHES = 10;

/**
 * Removes the photo files that no longer belong on the server and returns how many went.
 *
 * @param {() => Promise<string[]>} toClear the next files to remove; a removed file is not named again
 * @param {(names: string[]) => Promise<number>} remove removes files and returns how many it removed
 */
export async function clearPhotos(toClear, remove) {
  let removed = 0;
  for (let batch = 0; batch < BATCHES; batch++) {
    const names = await toClear();
    if (names.length === 0) break;
    const gone = await remove(names);
    if (gone === 0) throw new Error(`the store removed none of ${names.length} files`);
    removed += gone;
  }
  return removed;
}
