# Challenging a claim

This library is an argument, not a set of instructions. Every claim in it can be challenged by anyone, and the test suite is the referee. This file says what a claim is, what a challenge has to contain, and which rule it is testing.

## What a claim is

A claim is a sentence the app will repeat to someone as true. A protocol is not one claim; it is a bundle:

- the **direction**: morning light entrains the clock;
- the **dose**: ten minutes in a clear sky;
- the **window**: within the first hour of waking;
- the **mechanism**: through the suprachiasmatic nucleus.

A tier belongs to a claim, not to an entry. When an entry carries a number the evidence does not cover, the entry is doing two jobs with one grade, and the weaker half inherits the stronger half's tier. That is the mistake this library is most likely to make, because it is the easiest one to make: the number is the part people act on.

## What every claim must carry

1. **A source.** An episode or newsletter with a date, and a timestamp when the source is an episode; or a paper.
2. **A tier** from the four-point scale in `protocols.json`, with a summary of what the human evidence actually supports and what would change it.
3. **A paper with a DOI or a URL** a reader can open, whenever the tier is `established`.
4. **The paper's conflicts of interest**, disclosed in the entry. The requirement lives in `papers.lock.json`, not in the prose it governs, so it cannot be deleted along with the disclosure.
5. **The departure, where there is one.** If the app does something he does not say, the entry says so in `deviation_from_source`.

## What a challenge is

A challenge says one of those is wrong:

- the tier is too high, or too low;
- the source does not say what the entry attributes to it;
- the number was never measured;
- a conflict of interest is missing;
- the app departs from him and the entry does not say so.

A challenge is not a preference. "I don't like the ten minutes" is not a challenge. "The ten minutes was never a measured dose" is.

## What a challenge has to contain

- the claim, named by protocol id (`light.morning`) and quoted;
- the rule it tests, by id from the list below (`R7`);
- the evidence: a source with a DOI or URL, and the tier you would give the claim;
- the smallest change that would settle it: which field, from what to what;
- what you ran.

## How a challenge is judged

1. File an issue with the challenge template. An argument on its own gets an answer, not a merge.
2. A challenge that carries a change becomes a pull request against `protocols/protocols.json`, or against the validator when the rule itself is the thing that is wrong.
3. CI runs the referee, which is `validate.py`, the mutation suite in `mutations.py` and `build.py --check` in `ci.yml`. A pull request that changes the data must also name the rule it tests, and the gate in `challenge.yml` fails it otherwise. That is the line between an argument and a change.
4. It merges when the data validates, the mutation suite still rejects every case it is meant to reject, the sheet is rebuilt, and a person has read the tier you propose. CI checks the arithmetic of a tier. Only a reader can check whether the tier is honest, and that is the part worth arguing about.

## The rules

| Id | Rule | What enforces it |
| --- | --- | --- |
| R1 | A claim names its source, with a date, and a timestamp when the source is an episode. | `validate.py`: source kind, date and timestamp checks |
| R2 | An `established` entry cites at least one paper, and that paper has a DOI or a URL a reader can open. | `validate.py`: `established` requires a paper with an address; mutation m06 |
| R3 | A paper's conflicts are disclosed, and the requirement lives in `papers.lock.json` rather than in the entry it governs. | `validate.py`: disclosures and the papers lock; mutations m01-m05, m10, m14, m15, m17, m25 |
| R4 | A part may not outrank its whole: no sub-claim is tiered above its entry. | `validate.py`: claim tiers; mutations m09, m16 |
| R5 | A claim split into parts takes the tier of its strongest part, no more. | `validate.py`: claim tiers; mutation m20 |
| R6 | A split has to actually split: a sub-claim may not repeat the headline. | `validate.py`: claim tiers; mutation m32 |
| R7 | Every part of a claim carries its own tier. A dose, a window, a temperature, a cut-off or a superlative may not inherit the entry's tier by sitting inside it. | `validate.py` enforces the arithmetic (R4 to R6); the honesty of each tier is enforced by review |
| R8 | Where the app departs from the person it quotes, the entry says so. | review, and `build.py` prints every departure on the sheet |
| R9 | An id is permanent. Renaming one is a migration, not an edit. | `validate.py`: the id lock; mutation m31 |
| R10 | Nothing in `if_missed` schedules anything, and a missed day is not a debt. | `validate.py`: the closed `if_missed` object; mutations m07, m08, m11, m12, m23 |
| R11 | A reference-only entry is never scheduled. | `validate.py`; mutations m07, m08 |
| R12 | The sheet is generated, never edited. | `build.py --check` |

R7 and R8 have no mechanical referee, and saying so is part of the point. A suite can check that a split exists and that its arithmetic holds. It cannot check that the tier you gave a number is the right one.

## When the rule itself is wrong

A rule can be challenged like a claim. That is a pull request against `validate.py`, `mutations.py` and this file together, and the mutation suite has to gain the case that proves the new rule rejects something. A rule with no failing case is a sentence, not a check.
