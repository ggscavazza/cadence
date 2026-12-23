# Coverage

What "all the protocols" means here, topic by topic, so the claim is auditable rather than a phrase.

Method: the topics are the ones Huberman Lab itself publishes on `hubermanlab.com/topics`, fetched 23 December 2026. Each is marked covered, partial, excluded, or out of scope, with the protocol ids that carry it or the reason it does not. A topic marked partial names what is missing.

Statuses are judgments and can be argued with. The point is that nothing is silently absent.

| Topic | Status | What carries it, or why not |
| --- | --- | --- |
| Sleep Hygiene | Covered | `sleep.consistency`, `sleep.environment`, `sleep.winddown`, `sleep.alcohol`, `rest.nsdr` |
| Light Exposure and Circadian Rhythm | Covered | `light.morning`, `light.afternoon`, `light.evening-dim`, `sleep.environment`, `travel.jetlag` |
| Building Your Daily Routine | Covered | The day template, the phases, the minimal day, `simulate.py`, and `move.morning` as the first movement of the day |
| Caffeine Science | Covered | `caffeine.delay`, `caffeine.cutoff` |
| NSDR, Meditation and Breathwork | Covered | `rest.nsdr`, `focus.meditation`, `breath.sigh`, `breath.cyclic-sighing`, `breath.box` |
| Cold Plunges and Deliberate Cooling | Covered, with limits | `cold.exposure`. The limits are in the entry: no fat-loss claim, no immersion after resistance training, no breath-holds |
| How to Regulate Your Nervous System | Covered | The three breathing entries, `stress.panoramic`, `cold.exposure`, `rest.nsdr` |
| Focus and Concentration | Covered | `focus.block`, `focus.visual`, `focus.noise`, `focus.meditation` |
| Alcohol, Tobacco and Cannabis | Partial | `sleep.alcohol` covers alcohol timing. Tobacco and cannabis have no entry: the app gives no substance advice, and his cannabis material is not a protocol |
| Diet & Nutrition | Partial | `food.window`, `food.post-meal-walk`. Macronutrient targets, protein per kilogram and calorie prescription are deliberately absent: they are prescriptions, not protocols, and the app is not a diet app |
| Fitness and Workout Routines | Partial, by design | `train.timing` owns the window and the conflicts; the programme itself belongs to the training engine, not to this library |
| Sauna and Heat Exposure | Excluded | Equipment and real contraindications (pregnancy, blood-pressure medication, heart conditions). Reason recorded in `excluded` |
| Supplementation | Excluded by policy | `supplements.sleep` is reference-only: no amounts, never scheduled, never prompted. The reasoning is in `excluded` |
| Optimizing Your Environment | Partial | `sleep.environment` and `light.evening-dim` cover the room. Workspace light and ergonomics are not protocols he gives times for, so they are not entries |
| The Brain and Neuroplasticity | Partial | `rest.nsdr` and `focus.block` are the actionable parts. The rest of the material is mechanism, not a protocol |
| Mental Health | Partial | Light, sleep, breath and rest entries. Clinical conditions are out of scope and the app says so once, in the library |
| Motivation and Willpower | Partial | The one actionable rule, avoid stacking dopamine inputs, is recorded as a caution in `caffeine.delay` and the caffeine source. No standalone entry, because he presents the rest as mechanism |
| Memory and Learning | Out of scope | Spaced repetition and testing effects are study techniques, not daily physiological protocols. `focus.block` covers the attention half |
| Achieving Goals and Building Habits | Out of scope | Goal-setting and habit formation are planning practices without a time or a dose. `sleep.consistency` and `train.timing` are the two habit-shaped protocols here |
| Emotional Intelligence and Relationships | Out of scope | No protocol shape, and the app has no business scripting anyone's relationships |
| Hormone Health | Out of scope | Medical territory: testing, treatment, replacement |
| Male Sexual Health | Out of scope | Medical, and not something an app should schedule |
| Female Sexual Health | Out of scope | Medical, and not this user's |
| The Science of ADHD | Out of scope | Clinical. The app points at a clinician and does not manage it |
| Unlocking Creativity | Out of scope | No protocol with a time or a dose |
| Society and Technology | Out of scope | Commentary, not protocols |
| General Health | Out of scope | Umbrella topic with nothing specific to carry |

## What this table does not claim

It does not claim the library contains every protocol he has ever described. It claims that every topic his own site publishes has been looked at, that the protocols inside the covered topics are in the library, and that every absence has a reason written down.

Two known absences inside covered topics, both deliberate and both stated in the entries:

- **Gratitude.** He presents it as a practice without a time, a dose or a protocol shape. Adding one would mean inventing the shape, which is the one thing this library refuses to do.
- **Cyclic hyperventilation and breath-holds.** He covers them and warns about fainting and shallow-water blackout. They need supervision, and they are in `excluded` with that reason.

## How to keep this honest

When a new protocol is added, it lands in a topic row here. When a topic moves from partial to covered, the row changes and the changelog says why. If a reviewer finds a topic missing from this table, that is a bug in the table, not a judgement call.
