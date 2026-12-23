# How a day is assembled

The app is not a tracker with a protocol tab. It is one plan for today, assembled from the library, that changes when the day changes.

## What the scheduler needs

| Input | From | Used for |
| --- | --- | --- |
| Wake time | the person, or the phone's first unlock | every morning anchor |
| Bedtime target | the person, or a rolling average of when they actually slept | every evening anchor and the caffeine cut-off |
| Sleep flag | one tap in the morning ("short night") | the recovery branch |
| Meals | logged, or inferred from a lunch and dinner default | post-meal walks |
| Training session | the training engine: type, duration, suggested slot | the training window and the cold conflict |
| Day flags | sick, travelling, high stress | the adaptation rules |
| Weather | the day's forecast high and heat index | the heat branch |

Nothing else. The scheduler does not need a wearable, a location history or a food diary, and it must not ask for one.

## The assembly, in order

1. **Fix the two anchors.** Wake time and bedtime target become the day's frame. Everything else is an offset from one of them. If either is missing, use the stored value and say so once, without a modal.
2. **Place the morning.** `sleep.consistency` and `light.morning` are pinned to wake+0 and wake+0..60. `move.morning` and `caffeine.delay` follow if the morning has room. On a short-night flag, the morning keeps its shape and the training session moves instead.
3. **Place the first block.** `focus.block` goes into the 1-4 hours after waking, or wherever the person's calendar has a gap of 90 minutes. If there is no gap, it becomes a 25-minute block and the card says so.
4. **Place the middle.** `caffeine.cutoff` is computed from bedtime (10 hours before, or 8 if the person has said 8 works) and shown as a marker, not a task. Lunch triggers the post-meal walk; the afternoon dip triggers `rest.nsdr` at wake+6 to wake+9.
5. **Clamp the afternoon light to sunset.** `light.afternoon` is nominally wake+8 to wake+12, but it is clamped to 45 minutes before sunset at the person's location. In Chennai in December that pulls it to about 17:15, which is correct.
6. **Build the evening backwards from bed.** Lights down at bed-5h, kitchen closed at bed-3h, five minutes of breathing and the warm shower at bed-2h to bed-1h, room set up in the last half hour.
7. **Resolve collisions.** Two slots never both demand attention. The rules, in order: a fixed-time slot beats a flexible one; an anchor beats a core; an earlier slot beats a later one; anything optional is dropped first. If two anchors genuinely collide, the app shows the earlier one and moves the other to the nearest open window within its own bounds, or drops it for the day with one line.
8. **Cap the day.** At most three prompts: the morning anchor, the current slot, the evening dim. None after the evening dim. If the assembled day has more slots than that, drop in this order: optional, then the second post-meal walk, then the focus block's visual habit, then the breath practice.

## Two worked examples

Both tables are printed by the simulator, not written by hand:

```
python3 simulate.py --wake 07:00 --bed 23:00 --date 2026-12-23
python3 simulate.py --wake 08:30 --bed 00:30 --date 2026-12-23
```

`test_day.py` pins the rules these tables follow: offsets from wake and bed, the sunset clamp, the three-prompt cap, the heat and sick branches, the minimal day, and that a reference-only entry is never scheduled.

**A 07:00 wake, 23:00 bed, Chennai in December. Sunset 17:48.**

| Time | Slot | Role |
| --- | --- | --- |
| 07:00 | sleep.consistency | anchor |
| 07:05-07:15 | light.morning | anchor |
| 07:15-07:25 | move.morning | core |
| 08:30 | caffeine.delay | core |
| 09:00-10:30 | focus.block | core |
| 13:00 | caffeine.cutoff | anchor |
| 13:15-13:25 | food.post-meal-walk | core |
| 15:00-15:10 | rest.nsdr | core |
| 16:00-16:10 | light.afternoon | core |
| 18:00 | light.evening-dim | anchor |
| 20:00 | food.window | anchor |
| 20:15-20:25 | food.post-meal-walk | core |
| 21:00-21:05 | breath.cyclic-sighing | core |
| 21:30-21:50 | sleep.winddown | core |
| 22:30 | sleep.environment | anchor |

**An 08:30 wake, 00:30 bed. The same template, shifted.**

| Time | Slot | Role |
| --- | --- | --- |
| 08:30 | sleep.consistency | anchor |
| 08:35-08:45 | light.morning | anchor |
| 08:45-08:55 | move.morning | core |
| 10:00 | caffeine.delay | core |
| 10:30-12:00 | focus.block | core |
| 13:15-13:25 | food.post-meal-walk | core |
| 14:30 | caffeine.cutoff | anchor |
| 16:30-16:40 | rest.nsdr | core |
| 17:03-17:13 | light.afternoon | core |
| 19:30 | light.evening-dim | anchor |
| 20:15-20:25 | food.post-meal-walk | core |
| 21:30 | food.window | anchor |
| 22:30-22:35 | breath.cyclic-sighing | core |
| 23:00-23:20 | sleep.winddown | core |
| 00:00 | sleep.environment | anchor |

Nothing is re-authored for the second day. The offsets do the work, which is the whole reason the template is anchored to wake and bed rather than to clock times.

## When something is missed

A missed protocol produces one line and one next action. It never produces a red mark, a broken streak or a score.

| Missed | What the app does |
| --- | --- |
| Morning light | Offers afternoon light today. Nothing is owed tomorrow. |
| The whole morning | Collapses to the minimal day for the rest of today. |
| Caffeine cut-off | Keeps the wake time, dims earlier, says to expect a lighter night. |
| Training | Offers to move it later in the week, keeping a recovery day between hard sessions. |
| Three or more anchors | Says nothing about the misses; shows only what is still ahead. |
| Nothing at all, all day | Nothing. The next morning is the next day, not a debt. |

## The minimal day

Three things: morning light, the caffeine cut-off, lights down. On a day where nothing else happens, these still move sleep. The card for a collapsed day shows exactly these three and a line explaining why, once.

## When it is 35C and humid

Chennai is the case this design has to survive, not the exception. Two of the protocols most worth doing happen outdoors, and heat illness is a worse outcome than a missed walk.

- **Hours.** Outdoor slots move to before 08:00 or after 18:30. The morning light slot already sits at wake+0 to +60, so it is usually fine; the post-meal lunch walk is the one that has to move or come indoors.
- **Shade counts.** Outdoor shade is still far brighter than any indoor light, so morning light in shade, or on a balcony under cover, does the job. Standing in direct sun to get light does not.
- **Water.** The walk and the light slot carry water. The app does not track intake.
- **The stand-in.** When the heat index is dangerous, the post-meal walk becomes an indoor walk or standing for the same time. The glucose effect is smaller and still worth having.
- **What gets dropped.** The afternoon light slot, because it is the one that lands in the hottest part of the day and the app has a substitute for it: dim earlier instead.
- **Cold exposure** is not a heat remedy. Do not offer it to someone who is overheated or dehydrated.

## The interface with the training engine

The training plan owns what the session is. This library owns when it can sit and what it cannot touch:

- A hard session should not be scheduled inside three hours of bedtime if the person has ever flagged that late training costs them sleep.
- Cold exposure never follows a resistance session within four hours; the scheduler moves it before training or six to eight hours after.
- The morning movement slot is not the workout. If the workout is already first thing, the morning movement slot is satisfied by it and disappears.
- The protocol library exposes `train.timing` with a window and a conflict rule; it never generates sets, reps or sessions.

## The screen

One screen, today only, dark by default. At the top, one sentence naming what today is for, built from what the person did yesterday and what the training plan has scheduled: "Yesterday was a hard session and a short night. Today is light, movement and an early night." Below it, a single column of today's slots in time order, and only the current one is open: its name, one line of instruction, and one button that says what you did rather than "complete". The next slot sits closed underneath with its time; everything already done collapses into a thin checked line you can tap to undo. There is no library tab, no ring, no chart and no score. The only number the app keeps is in the weekly view and it is a count in words: eleven of the last fourteen mornings had the morning anchor. Never a percentage, never a target, never a colour. Tapping the open slot's title, not its button, opens a sheet with three things in this order: what he actually says about it, how strong the evidence is in plain words from the library's own scale, and the episode and timestamp it came from. At the bottom of the screen, one line that only appears when the day has already gone sideways: "If today falls apart, do these three." Nothing else lives on this screen.

## What the app must not do

- No library as a home screen. The library is where you go from an item, not where you start.
- No evidence badge on the daily card. The label belongs in the detail sheet, where it is read rather than scored.
- No doses, no supplement amounts, no purchases, no device requirements.
- No streak that can break, and no notification that reports a miss.
- No claim of treatment, diagnosis or medical advice anywhere.
- No more than three prompts a day, and none after lights down.
- The fourteen-morning count is never a percentage, never a target, and never a colour.

## The line at the top

One sentence, generated from the day's state rather than written per day: `simulate.headline(flags, yesterday)` takes today's flags and yesterday's summary and returns the sentence the screen shows.

The states are a table (`simulate.STATES`), not an if-chain, and there are eight of them in priority order: unwell, a short night and a hard session together, a short night, a hard session, travelling, heat, a collapsed day, and the default. Each state names the planner branches it answers, and the planner's own branch list is a table too (`simulate.FLAGS` for today's flags with the change each one makes, `simulate.DEBUG_FLAGS` for the harness-only switches that get no sentence, `simulate.YESTERDAY_KEYS` for what the planner reads from yesterday). The rule that keeps the two lists honest: every branch has a sentence, and no sentence exists for a branch that does not. Both directions are tested, so a new planner branch without a sentence fails the build, and an unknown flag raises instead of being silently ignored.

Yesterday is an input to the plan, not only to the sentence. `build_day(..., yesterday={"hard_training": True})` drops cold, because cold within four hours of resistance training costs the adaptation, and adds a note saying no second session and an easy walk. A short sleep is handled as a short night. The rule that forced this: a sentence may not claim a change the plan does not make. It is capped at 120 characters and contains no percentage and no target, for the same reason the fourteen-morning count is a phrase rather than a progress bar.

It is generated because a hand-written line drifts from the day it describes, and the drift is invisible: the sentence still reads well while the plan underneath it has changed. Two tests hold it in place, one that each state produces its own sentence and one that no sentence grows into a paragraph or a number.
