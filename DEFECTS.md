# What the machinery found, in the order it found it

Seven defects that no amount of reading caught. Each one had a correct half and a wrong half, and the wrong half was only visible in what the app would do with the data. This list exists because the persuasive claim in this package is not that the protocols are right, it is that the checking found things a careful reader did not.

## 1. A reference-only entry a scheduler could prompt

The supplement entry was marked reference-only, and it carried a window. Any scheduler that placed entries by window would have prompted it. Found by `validate.py`, which now refuses a reference-only entry with a non-null anchor, a non-null `window_min`, or `practice.scheduled` left true.

To a reviewer: the entry said it was reference-only and it read as reference-only, because the flag was in a field nobody's scheduler consults. Three separate fields had to agree and only one of them said so.

## 2. A contraindication with no safety text

An entry carried a condition that routes to a clinician and nothing a person could read. Found by `validate.py`, which now refuses a contraindication without a note, and by `test_contract.py`, which refuses a note too short to explain anything.

To a reviewer: the gate was correct and silent. The data said "ask a clinician" in a field the screen does not draw, so the app would have shown the protocol and said nothing.

## 3. Numbers presented as tested that no one had tested

The cold-exposure eleven minutes a week traces to Søberg 2021, which recorded what seven Danish winter swimmers habitually did; it was not a dose assigned to anyone. Found by chasing every graded number to its source and reading the abstract.

To a reviewer: the number was right, the citation was right, and the relationship between them was invented by the summary that travelled with the number. A citation proves a paper exists, not that the paper says the thing.

## 4. Numbers with no statement of where they came from

Twenty-three fields carried a number and none carried a basis. Found by adding `dose_basis` and a validator rule that refuses a number without one.

To a reviewer: a number in a JSON file looks equally authoritative whether a trial produced it or a podcaster said it once. The absence of a basis is invisible in review precisely because it looks like data.

## 5. Prose that had drifted from the data

Three of five corrections in one pass were documentation lag: a stale count, a source register missing a paper, a summary sentence that lagged a basis change. Found by `docs_check.py`, which compares the documents with the data and regenerates the one that can be generated.

To a reviewer: prose does not fail when the data changes, it keeps reading well. Every document here was internally consistent and wrong about the file beside it.

## 6. A weekly gate that never reached the week

The cold contraindication was enforced in the day planner and absent from the weekly one, so the week could schedule cold for a condition the day would have refused. Found by `test_week.py`.

To a reviewer: two consumers, one rule, and the rule lived in the consumer that was written first. This is the defect this library is most prone to, because the data was correct in both cases.

## 7. A flag that changed nothing while the screen claimed it had

The sick flag dropped training and cold, and the ordinary day schedules neither, so the plan was identical to a normal day while the headline read "no training". Found by the contract test that requires every flag to change the day, on its first run.

To a reviewer: the branch existed, the sentence existed, and only the two together were wrong. Reviewing either half would have passed it.

## 8. The general form, which is a rule rather than an instance

The sick flag and the yesterday keys are the same defect twice: a state the planner does not branch on is indistinguishable, from the outside, from a state it handles. Both produced a sentence the plan did not carry, and both passed review because each half was correct.

The rule that came out of it: any flag or key that changes the sentence must be proved to change the plan. `test_contract.py` asserts it in both directions, every branch has a sentence and every sentence has a branch, and every flag and yesterday key changes the day. A new state cannot be added without a test showing what it does.

To a reviewer: a state the planner ignores looks exactly like a state it handles, so the only reliable proof is the plan changing. That is a mechanical check rather than a judgement call, which is why it belongs in the build and not in a review.

## 9. A dose the app can place somewhere the entry never said

`caffeine.cutoff` states its dose as a window: `practice.window_min` is `[-600, -480]`, `window_is_dose` is
true, and `dose_basis.window_min` grades it `his_heuristic`, with the note that ten hours is a synthesis of his
three published versions and that Drake tested 0, 3 and 6. The day planner anchors the marker at
`bedOffset(-600)` (`core/src/main/kotlin/dev/cadence/core/Day.kt:224`), and bounded placement can move a slot
afterwards, so the time the app draws is not necessarily the window start the entry states.

Nothing ties the two together. `DayTest` asserts wall-clock literals - 13:00 for one fixture, 14:30 for another -
rather than asserting that the marker equals the entry's `window_min` start. Those literals are right only while
the fixtures keep the bed times that produce them; change a fixture and the test still passes while proving less
about the number.

The simulator agreeing at 13:00 for a 23:00 bed is arithmetic, not evidence. It is `bed - 600` in one place and a
literal in another, and the two will part company the first time either moves.

Found by checking an issue's claim against the planner rather than against the issue's own text: the wording
disagreement it reported is gone, and the check it asked for was never written. That is the difference a closed
issue would have hidden.

To a reviewer: entry 7's shape, one layer out. The data is right and the consumer is not tied to it, and the tie
is a test - "the marker equals the entry's window start" - rather than a convention.

## The pattern

Every entry above is correct data with a wrong consumer. The checks validate the data; the simulators are the only thing validating what the app does with it. That is why the tests are the deliverable that matters here, more than the protocols.

## Known gap, not yet a defect: `covers` can disagree with `text`

A disclosure now carries a closed set of `covers` tokens and a free-text `text`, and nothing checks that the two agree. A caveat could say the sample was students while declaring `covers: ["funding"]`, and every rule in the build would pass: the tokens are legal, the key is a real paper, the text is long enough.

The obvious check is keyword matching, and it is the wrong one. It is the same artefact `coverage.py` produced: a token counts as covered because its longest literal appears somewhere, so the check passes on wording rather than on meaning, and 99 of 99 becomes a phrase-matching result rather than a fact. A check that can be satisfied by writing the word is worse than no check, because it looks like one.

Two honest options, neither taken yet:

1. **Read them.** A disclosure is one or two sentences, there are four of them, and a reviewer comparing tokens to text takes a minute. This is what happens now, and it is fine while the number is four.
2. **Make the mismatch impossible.** Split the caveat so each token carries its own sentence: `covers: {funding: "...", design: "..."}`. Then a token cannot exist without text under it, and the free-text/closed-set pair disappears. The cost is another schema change on a night that has already had three, which is the argument for waiting until a fifth disclosure arrives or the first mismatch is found in review.

Recorded here rather than fixed, because a known gap with a reason is worth more than a check that cannot fail.
