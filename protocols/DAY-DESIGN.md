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

**A 07:00 wake, 23:00 bed, office day.**

| Time | Slot | Why it is there |
| --- | --- | --- |
| 07:00 | Same wake time | anchor |
| 07:05-07:20 | Morning light, walking to the gate | light plus movement in one action |
| 08:45 | First coffee | wake+105 |
| 09:00-10:30 | Focus block | first 90 minutes of work |
| 13:00 | Caffeine cut-off | 10 hours before bed |
| 13:15 | Walk after lunch | 10 minutes, outside |
| 15:30 | Deep rest | the dip, and it is 8.5 hours after waking |
| 17:15 | Afternoon light | clamped to before sunset |
| 20:30 | Kitchen closed | bed-2.5h |
| 21:00 | Lights down, five minutes of breath | bed-2h |
| 22:00 | Warm shower | bed-1h |
| 22:30 | Room: dark, cool, phone away | last half hour |

**An 08:30 wake, 00:30 bed, day off.** The same template shifts: light at 08:35, coffee at 10:15, focus block 09:30-11:00, cut-off 14:30, dip at 17:00, afternoon light at 17:45, kitchen closed 22:00, lights down 22:30, shower 23:30, room 00:00. Nothing is re-authored; the offsets do the work.

## When something is missed

A missed protocol produces one line and one next action. It never produces a red mark, a broken streak or a score.

| Missed | What the app does |
| --- | --- |
| Morning light | Offers afternoon light earlier, and doubles tomorrow's target. |
| The whole morning | Collapses to the minimal day for the rest of today. |
| Caffeine cut-off | Keeps the wake time, dims earlier, says to expect a lighter night. |
| Training | Offers to move it later in the week, keeping a recovery day between hard sessions. |
| Three or more anchors | Says nothing about the misses; shows only what is still ahead. |
| Nothing at all, all day | Nothing. The next morning is the next day, not a debt. |

## The minimal day

Three things: morning light, the caffeine cut-off, lights down. On a day where nothing else happens, these still move sleep. The card for a collapsed day shows exactly these three and a line explaining why, once.

## The interface with the training engine

The training plan owns what the session is. This library owns when it can sit and what it cannot touch:

- A hard session should not be scheduled inside three hours of bedtime if the person has ever flagged that late training costs them sleep.
- Cold exposure never follows a resistance session within four hours; the scheduler moves it before training or six to eight hours after.
- The morning movement slot is not the workout. If the workout is already first thing, the morning movement slot is satisfied by it and disappears.
- The protocol library exposes `train.timing` with a window and a conflict rule; it never generates sets, reps or sessions.

## The screen

One screen, today only, dark by default. At the top, one sentence naming what today is for, built from what the person did yesterday and what the training plan has scheduled: "Yesterday was a hard session and a short night. Today is light, movement and an early night." Below it, a single column of today's slots in time order, and only the current one is open: its name, one line of instruction, and one button that says what you did rather than "complete". The next slot sits closed underneath with its time; everything already done collapses into a thin checked line you can tap to undo. There is no library tab, no ring, no chart and no score, because the only number the app keeps is in the weekly view and it is the share of the last fourteen days that had the morning anchor. Tapping the open slot's title, not its button, opens a sheet with three things in this order: what he actually says about it, how strong the evidence is in plain words from the library's own scale, and the episode and timestamp it came from. At the bottom of the screen, one line that only appears when the day has already gone sideways: "If today falls apart, do these three." Nothing else lives on this screen.

## What the app must not do

- No library as a home screen. The library is where you go from an item, not where you start.
- No evidence badge on the daily card. The label belongs in the detail sheet, where it is read rather than scored.
- No doses, no supplement amounts, no purchases, no device requirements.
- No streak that can break, and no notification that reports a miss.
- No claim of treatment, diagnosis or medical advice anywhere.
- No more than three prompts a day, and none after lights down.
