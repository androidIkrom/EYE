# Item-Alone Samples Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A saved item is found on any background, not only where it was learned, without losing any find that works today.

**Architecture:** While learning, every sample is stored twice: the square around the item (as now) and the same square with everything that is not the item painted gray ("item alone"). Finding keeps the square search exactly as it is; where the squares only half recognise something, the thing in the middle of the best square is cut out by the segmenter and compared alone. That check can add a find and can never take one away.

**Tech Stack:** Kotlin, MediaPipe tasks-vision 1.0.0 (`ImageEmbedder` MobileNetV3-Small, `InteractiveSegmenterLegacy` magic_touch), Room (no schema change), JUnit 4.

**Spec:** this document, sections "Evidence" and "Decisions". There is no separate spec.

## Evidence (offline, 4 saved item photos, 115 made-up frames on 6 other backgrounds)

| Measure | Value |
|---|---|
| Part of a learned square that is the item | 19–41 % |
| Same item, other background, squares only | cosine mean 0.50, min 0.23 (find needs 0.55) |
| Item alone vs item alone, mask a little off | 0.81–0.95 |
| Found, search as it is | 86 of 115 |
| Found, item-alone samples added to the same pool | 105 of 115 |
| Found, plus the item-alone check at 0.60 | 108 of 115 |
| Wrongly found with no item in view | 0 of 23 (item-alone score at most 0.28, square score at most 0.29) |
| Item-alone score when the segmenter is on the item | 0.70 and more |
| Fill colour margin (lowest true / highest false) | gray 0.70 / 0.24, black 0.61 / 0.33, blur 0.61 / 0.30 |
| Square says yes, check says no (the square's middle was not on the item) | 12 of 115 |
| Extra segmenter prompts (centroid, quarters, second square) | 0–1 more finds, up to 4x the calls |
| Cluttered real photo behind a pasted item | 7 → 8 of 15: the segmenter joins the item with the clutter |

Scripts: `exp_mask.py`, `exp_e2e.py`, `exp_point.py`, `exp_true.py` in the session scratchpad (embedder input mode `'01'`, the mode that reproduced the vectors stored by the app).

## Decisions

1. Fill is opaque gray `0xFF808080`: widest margin of the three tried.
2. Both kinds of vector go into the one existing pool (`item_embeddings`, no kind column). A score is the best cosine over all of an item's vectors, as now. Most of the gain (86 → 105) comes from this alone.
3. The check is additive: seen = square score ≥ needs (as now) OR (square score ≥ `LOOK_CLOSER` AND item-alone score ≥ `ALONE_MIN`). No veto: 12 of 115 good finds would have been thrown away by one.
4. One segmenter call per place, at the middle of the best square. More prompts bought nothing.
5. `ALONE_MIN = 0.60`. The check runs only from `LOOK_CLOSER = 0.35` up, so an empty view (square ≤ 0.29) costs nothing extra.
6. Items saved before this change keep their 12 square vectors and are found as before. No migration.
7. When the item alone is recognised, the next frame is tracked from the square around its outline (the square it was learned in), and that outline is the box shown.

## Global Constraints

- Only Y-owned paths: `core/items/`, `core/search/`, `items/`, `search/`, their tests. Branch `y/item-alone`. No change under `data/`, `scan/`, `core/scan/`, `speech/`, `shell/`.
- No git worktree. No AI co-author line in commit messages. `git add` the listed paths only (this plan file is unowned and stays out of commits). Push and PR only on the user's word.
- Before `./gradlew`: `export JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"`. Unit tests: `./gradlew --no-daemon -q testDebugUnitTest -PskipModels`. A quiet run with exit 0 is a pass; confirm the count in `app/build/test-results/testDebugUnitTest/*.xml`.
- Device only, never the emulator: `adb -s adb-13192704AA003312-2aTWiz._adb-tls-connect._tcp`.
- Unchanged values: `FIND_THRESHOLD 0.55`, `KEEP_THRESHOLD 0.45`, `LOOK_CLOSER 0.35`, `THRESHOLD 0.75`, `SAME_MIN 0.4`, `SQUARE_PAD 0.15`. `ItemSegmenter` is not touched (legacy API, key point in pixels).
- The gray picture is made in one place for learning and finding: `ItemEmbedder.embedAlone` → `ItemMask.alone`. Never a second copy of that logic.
- Every search log line carries both scores, so one device run shows what decided.
- Comments in the code's own style: plain sentences, the measured numbers named.

## Review Focus

1. An item saved before the change (12 square vectors) is found exactly as before — Task 3 test `oldItemsAreSeenBySquaresAlone`, Task 6 step D.
2. The segmenter gives nothing usable (table, whole view, a speck) — the squares decide alone; Task 3 test with `alone = null`.
3. The mask has another resolution than the frame — Task 1 test `aMaskOfAnotherSizeIsStretchedOverTheFrame`.
4. The learned square touches the frame's edge — Task 1 test `aSquareAtTheEdgeOfTheFrame`.
5. Embedding the gray picture fails for one sample — the square vector is still kept; Task 2 test `aSampleWithoutItsItemAlonePicture`.

---

### Task 0: Baseline

The working tree holds five untested-on-device fixes (white level, outline in find, near-search, short question, slipped-in word). They become the baseline every later task is compared with.

**Files:** all currently modified files (9, all Y-owned).

- [ ] **Step 1:** `git switch -c y/item-alone`
- [ ] **Step 2:** Device check of the installed build (the user runs find on a saved item; read logcat). Expected lines while the item stays in view: `Item search: 10 squares in <ms> ms, near 0.xx (needs 0.45), seen, outlined`. Write the typical ms down here as **T0**: it is the speed every later build is held to. If T0 is over 1000, stop and report: the segmenter call is the cost and must be thinned before anything is added.
- [ ] **Step 3:** Run the unit tests. Expected: 733 tests, 0 failed.
- [ ] **Step 4:** Commit the nine files: `Judge white against the frame, outline the found item, search near it, ask shorter, forgive a slipped-in word`.

### Task 1: The gray picture (`ItemMask.alone`)

**Files:**
- Modify: `app/src/main/java/com/nungil/core/items/ItemMask.kt`
- Test: `app/src/test/java/com/nungil/core/items/ItemMaskTest.kt`

**Interfaces:**
- Produces: `ItemMask.ALONE_FILL: Int = 0xFF808080.toInt()` (companion const) and
  `fun alone(pixels: IntArray, left: Int, top: Int, w: Int, h: Int, frameWidth: Int, frameHeight: Int, fill: Int = ALONE_FILL)` — `pixels` is the `w` x `h` part of the frame that starts at (`left`, `top`), row by row; every pixel not on the item becomes `fill`, in place. Frame pixel (fx, fy) is on the item when `inside[(fy * height / frameHeight) * width + fx * width / frameWidth]`.

- [ ] **Step 1: Failing tests**

```kotlin
@Test fun theItemAloneKeepsItsPixelsAndGraysTheRest() {
    val mask = ItemMask.of(square(20, 6, 13), 20, 20)!!
    val pixels = IntArray(400) { 0xFF000000.toInt() or it }
    mask.alone(pixels, 0, 0, 20, 20, 20, 20)
    assertEquals(ItemMask.ALONE_FILL, pixels[2 * 20 + 2])
    assertEquals(0xFF000000.toInt() or (10 * 20 + 10), pixels[10 * 20 + 10])
    assertEquals(ItemMask.ALONE_FILL, pixels[10 * 20 + 5])
    assertEquals(0xFF000000.toInt() or (10 * 20 + 6), pixels[10 * 20 + 6])
}

@Test fun aPartOfTheFrame() {
    // The 10 x 10 part that starts at (5, 5): the item is its columns and rows 1..8.
    val mask = ItemMask.of(square(20, 6, 13), 20, 20)!!
    val pixels = IntArray(100) { 0xFF123456.toInt() }
    mask.alone(pixels, 5, 5, 10, 10, 20, 20)
    assertEquals(ItemMask.ALONE_FILL, pixels[0])
    assertEquals(0xFF123456.toInt(), pixels[1 * 10 + 1])
    assertEquals(0xFF123456.toInt(), pixels[8 * 10 + 8])
    assertEquals(ItemMask.ALONE_FILL, pixels[9 * 10 + 9])
}

@Test fun aMaskOfAnotherSizeIsStretchedOverTheFrame() {
    // A 20 x 20 mask over a 40 x 40 frame: the item is frame pixels 12..27.
    val mask = ItemMask.of(square(20, 6, 13), 20, 20)!!
    val pixels = IntArray(1600) { 0xFF123456.toInt() }
    mask.alone(pixels, 0, 0, 40, 40, 40, 40)
    assertEquals(ItemMask.ALONE_FILL, pixels[20 * 40 + 11])
    assertEquals(0xFF123456.toInt(), pixels[20 * 40 + 12])
    assertEquals(0xFF123456.toInt(), pixels[20 * 40 + 27])
    assertEquals(ItemMask.ALONE_FILL, pixels[20 * 40 + 28])
}

@Test fun aSquareAtTheEdgeOfTheFrame() {
    // The last 8 columns and rows of the frame: nothing is read past its edge.
    val mask = ItemMask.of(square(20, 6, 13), 20, 20)!!
    val pixels = IntArray(64) { 0xFF123456.toInt() }
    mask.alone(pixels, 12, 12, 8, 8, 20, 20)
    assertEquals(0xFF123456.toInt(), pixels[0])          // frame (12, 12)
    assertEquals(ItemMask.ALONE_FILL, pixels[7 * 8 + 7]) // frame (19, 19)
}
```

- [ ] **Step 2:** Run `ItemMaskTest`; expected: compile error, `alone` unresolved.
- [ ] **Step 3:** Implement `alone` and `ALONE_FILL` as specified; mask indexes are `coerceIn` their range. KDoc names the measurement: gray kept true and false scores 0.70 / 0.24 apart, black 0.61 / 0.33.
- [ ] **Step 4:** Run `ItemMaskTest`; expected: 12 tests, 0 failed.
- [ ] **Step 5:** Commit both files: `Paint everything but the item gray`.

### Task 2: Two vectors per sample (`ItemEnrollmentGuide`)

**Files:**
- Modify: `app/src/main/java/com/nungil/core/items/ItemEnrollmentGuide.kt`
- Test: `app/src/test/java/com/nungil/core/items/ItemEnrollmentTest.kt`

**Interfaces:**
- Produces: `ItemEnrollmentGuide.View(vector, centerX, centerY, area, alone: FloatArray? = null)`; `samples: List<FloatArray>` = every kept square vector, then every kept non-null `alone` vector. `taken`, `total`, `percent()`, `isTheItem`, `hasMoved` unchanged (they read `vector` only).

- [ ] **Step 1: Failing tests**

```kotlin
@Test fun everySampleIsKeptAsItsSquareAndAsTheItemAlone() {
    val g = ItemEnrollmentGuide()
    fun both(deg: Double, x: Float = 0.5f, y: Float = 0.5f) = ItemEnrollmentGuide.View(at(deg), x, y, 0.1f, alone = at(deg + 90))
    repeat(3) { g.add(both(0.0)) }
    repeat(3) { g.add(both(20.0, x = 0.6f)) }
    repeat(3) { g.add(both(-20.0, x = 0.4f)) }
    repeat(3) { g.add(both(10.0, y = 0.6f)) }
    assertTrue(g.isDone)
    assertEquals(12, g.taken)
    assertEquals(24, g.samples.size)
    assertArrayEquals(at(0.0), g.samples[0], 1e-6f)     // the squares first
    assertArrayEquals(at(90.0), g.samples[12], 1e-6f)   // then the item alone
}

@Test fun aSampleWithoutItsItemAlonePicture() {
    val g = ItemEnrollmentGuide()
    g.add(ItemEnrollmentGuide.View(at(0.0), 0.5f, 0.5f, 0.1f, alone = at(90.0)))
    g.add(view(0.0))
    assertEquals(2, g.taken)
    assertEquals(3, g.samples.size)
}
```

- [ ] **Step 2:** Run `ItemEnrollmentTest`; expected: compile error, no parameter `alone`.
- [ ] **Step 3:** Add the parameter and change `samples`. Class KDoc gains one sentence: each sample is kept as its square and as the item alone, because the square is 19–41 % item and the same item on another background scored 0.50 against it.
- [ ] **Step 4:** Run `ItemEnrollmentTest`; expected: all pass, including the existing `assertEquals(12, g.samples.size)` (views without `alone`).
- [ ] **Step 5:** Commit both files: `Keep each sample as its square and as the item alone`.

### Task 3: The rule (`ItemMatcher.seen`)

**Files:**
- Modify: `app/src/main/java/com/nungil/core/items/ItemMatcher.kt`
- Test: `app/src/test/java/com/nungil/core/items/ItemMatcherTest.kt`

**Interfaces:**
- Produces: `const val ALONE_MIN = 0.6f`; `enum class Seen { BY_SQUARES, BY_ITEM_ALONE, NO }`;
  `fun seen(square: Float, needs: Float, alone: Float?): Seen` — `BY_SQUARES` when `square >= needs`; else `BY_ITEM_ALONE` when `square >= LOOK_CLOSER` and `alone != null && alone >= ALONE_MIN`; else `NO`.

- [ ] **Step 1: Failing tests**

```kotlin
@Test fun theItemAloneCanAddAFindAndNeverTakesOneAway() {
    val find = ItemMatcher.FIND_THRESHOLD
    assertEquals(ItemMatcher.Seen.BY_SQUARES, ItemMatcher.seen(0.55f, find, alone = 0.1f))
    assertEquals(ItemMatcher.Seen.BY_ITEM_ALONE, ItemMatcher.seen(0.40f, find, alone = 0.60f))
    assertEquals(ItemMatcher.Seen.NO, ItemMatcher.seen(0.40f, find, alone = 0.59f))
    // An empty view scored 0.29 at most: not worth a look, whatever the segmenter found there.
    assertEquals(ItemMatcher.Seen.NO, ItemMatcher.seen(0.34f, find, alone = 0.95f))
    // Once found it is kept at the lower score, as before.
    assertEquals(ItemMatcher.Seen.BY_SQUARES, ItemMatcher.seen(0.45f, ItemMatcher.KEEP_THRESHOLD, alone = null))
}

@Test fun oldItemsAreSeenBySquaresAlone() {
    // Nothing usable from the segmenter, or an item saved with squares only: the squares decide as they did.
    assertEquals(ItemMatcher.Seen.BY_SQUARES, ItemMatcher.seen(0.70f, ItemMatcher.FIND_THRESHOLD, alone = null))
    assertEquals(ItemMatcher.Seen.NO, ItemMatcher.seen(0.54f, ItemMatcher.FIND_THRESHOLD, alone = null))
}
```

- [ ] **Step 2:** Run `ItemMatcherTest`; expected: compile error, `seen` unresolved.
- [ ] **Step 3:** Implement. KDoc of `ALONE_MIN` names the measurement: the item alone scored 0.70 and more, a view without it 0.28 at most; a veto would have dropped 12 of 115 good finds.
- [ ] **Step 4:** Run `ItemMatcherTest`; expected: 6 tests, 0 failed.
- [ ] **Step 5:** Commit both files: `A rule for finding by the item alone`.

### Task 4: Learn both vectors

**Files:**
- Modify: `app/src/main/java/com/nungil/items/ItemEmbedder.kt`
- Modify: `app/src/main/java/com/nungil/items/ItemSight.kt`
- Modify: `app/src/main/java/com/nungil/items/ItemEnrollFragment.kt` (the `finish()` log line and its KDoc only)

**Interfaces:**
- Consumes: `ItemMask.alone` (Task 1), `View(..., alone)` (Task 2).
- Produces: `fun ItemEmbedder.embedAlone(frame: Bitmap, square: Box, mask: ItemMask): FloatArray?` — `ItemCrop.rect(square, ...)`, `frame.getPixels` of that rect, `mask.alone(pixels, left, top, w, h, frame.width, frame.height)`, `Bitmap.createBitmap(pixels, w, h, ARGB_8888)`, `embed(image)`. Null when the rect is null or the embedding fails.

- [ ] **Step 1:** Add `embedAlone` to `ItemEmbedder`.
- [ ] **Step 2:** In `ItemSight.see`, build the view with `alone = embedder.embedAlone(frame, square, mask)`. Nothing else in `see` changes.
- [ ] **Step 3:** In `ItemEnrollFragment.finish()`, log `"Item enrolled: ${guide.taken} samples, ${vectors.size} vectors, … s on the screen"`.
- [ ] **Step 4:** Run all unit tests (expected 741, 0 failed), then `./gradlew --no-daemon -q assembleDebug` (expected: no output).
- [ ] **Step 5:** Commit the three files: `Learn every sample twice: its square and the item alone`.

### Task 5: Find by the item alone

**Files:**
- Modify: `app/src/main/java/com/nungil/items/ItemTargetMatcher.kt`

**Interfaces:**
- Consumes: `ItemEmbedder.embedAlone` (Task 4), `ItemMatcher.seen` / `ALONE_MIN` (Task 3), `ItemWindows.square`, `ItemMask.of`.

- [ ] **Step 1:** Replace `outline()` and the body of `locate()` with the structure below. `score(bitmap, window)` keeps its meaning; a new `score(vector)` holds the `identify(vector, 0f)?.takeIf { it.id == itemId }?.score ?: 0f` line both use.

```kotlin
/** The thing in the middle of a square: its outline, the square it would be learned in, how much it alone looks like the item. */
private class Thing(val box: Box, val square: Box, val score: Float)

private class Verdict(val seen: ItemMatcher.Seen, val square: Box, val shown: Box, val alone: Float?)

private fun thingIn(bitmap: Bitmap, square: Box): Thing? {
    val answer = segmenter?.at(bitmap, square.centerX, square.centerY) ?: return null
    val mask = ItemMask.of(answer.values, answer.width, answer.height, square.centerX, square.centerY) ?: return null
    val own = ItemWindows.square(mask.box, bitmap.width, bitmap.height)
    return Thing(mask.box, own, embedder.embedAlone(bitmap, own, mask)?.let { score(it) } ?: 0f)
}

/** [square] scored [squareScore] against the samples: is the item there, where is it tracked from, what is shown. */
private fun judge(bitmap: Bitmap, square: Box, squareScore: Float, needs: Float): Verdict {
    val thing = thingIn(bitmap, square)
    val seen = ItemMatcher.seen(squareScore, needs, thing?.score)
    val itIs = thing != null && thing.score >= ItemMatcher.ALONE_MIN
    val inside = thing != null && thing.box.area < square.area &&
        thing.box.centerX in square.left..square.right && thing.box.centerY in square.top..square.bottom
    return Verdict(seen, if (itIs) thing!!.square else square, if (itIs || inside) thing!!.box else square, thing?.score)
}
```

`locate()`:
1. `kept = lastSquare`, `needs = KEEP_THRESHOLD` when kept, else `FIND_THRESHOLD`.
2. When kept: score `ItemWindows.around(kept)`; if the best is ≥ `LOOK_CLOSER`, `verdict = judge(bitmap, best window, best score, needs)`.
3. When there is no verdict or it says `NO`: the grid and the closer look exactly as now, giving `bySquares` (the existing `closer?.takeIf { … } ?: ItemWindows.locate(…)` expression) and `top = max(grid best, closer best)`. Then `verdict = judge(bitmap, bySquares, top, needs)` when `bySquares != null`; else, when `top >= LOOK_CLOSER`, `judge(bitmap, the better of the closer window and the grid's best window, top, needs)`; else null.
4. `lastSquare = verdict.square` when seen, else null. Return `verdict.shown` when seen, else null.
5. Log, once a second: `Item search: <n> squares in <ms> ms, near 0.xx, grid 0.xx, closer 0.xx (needs 0.xx), alone 0.xx (needs 0.60), seen by squares | seen by the item alone | not seen[, outlined]` — `alone -` when there was no thing; `outlined` when `shown` is not the square.

- [ ] **Step 2:** Update the class KDoc: the squares search as before; the item alone is checked where they half recognise it; it adds finds, never removes one (the numbers from "Evidence").
- [ ] **Step 3:** Run all unit tests (741, 0 failed) and `assembleDebug`.
- [ ] **Step 4:** Commit the file: `Find an item by itself where the squares only half know it`.

### Task 6: Device verification (the gate)

Install: `adb -s <device> install -r app/build/outputs/apk/debug/app-debug.apk`, then `logcat -c`. The user does A–E; the log is read after each.

| | The user does | Pass |
|---|---|---|
| A | Adds a new item on a table | `Item enrolled: 12 samples, 24 vectors`; time on screen no longer than before (~50 s) |
| B | Finds it where it was learned | seen on every frame it is in view; `ms` while tracking no more than T0 + 100 |
| C | Puts it on another surface (bed, floor, chair) and finds it | seen within 3 frames of being in view; the line shows `alone ≥ 0.60` or `seen by squares` |
| D | Finds an item saved before this build ("My black box") | seen as before (`seen by squares`) |
| E | Points away, and at the learned place with the item taken away | `not seen`; `alone` under 0.60 |

What a failure means, and the one thing to do about it:

- B or D fails → a regression in Task 5; `git revert` its commit, compare the log with the Task 0 baseline, do not tune thresholds.
- C fails with `alone` between 0.40 and 0.60 on the item and under 0.35 in E → set `ALONE_MIN` to the midpoint of the two; one constant, one test value.
- C fails with `alone -` or `alone` near 0 → the segmenter is not on the item; report the log, do not add prompts (they bought nothing offline).
- E fails by squares (learned place, item gone) → known weakness of squares (0.56 offline), unchanged by this plan; report, separate work.
- `ms` over T0 + 100 while tracking → run the segmenter on every second tracked frame; separate small change.

- [ ] A–E pass, or the table's action was taken and A–E repeated.
- [ ] Push and open the PR only when the user says so.
