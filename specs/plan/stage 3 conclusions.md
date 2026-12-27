# Stage 3: conclusions

**Purpose.** The app says what the evidence means, lets the data out, and is useful off the charger.

**Before you start.** Stage 2's gate has passed. The packages here are independent; build them in any order.

## 1. A trend in words

**Built.**

**Rules.**

1. The graph draws the gauge capacity of each useful session, and a moving median of 5 once there is a trend. Weak sessions have no capacity to draw.
2. The conclusion is one sentence: "Stable over 4 months", "About 4% lower in 6 months", "Readings are too noisy to tell", "More charges are needed".
3. "Lower" needs 6 sessions or more over 60 days or more. It compares the oldest sessions with the newest, and names the time between them.
4. The comparison uses sessions of like kind: a similar level window and a temperature within 5 °C. A gauge reads less capacity when cold, so winter against summer is a false fall. When too few like sessions exist, the sentence is "Too few comparable charges to tell".

**Sketch:** the trend card with the sentence and the median line, in `../sketches/stage-2-3-screens.html`, approved on 2026-12-26.

**Done when** unit tests give the right sentence for: a stable series, a real fall, a fall that is only cold sessions against warm ones, and 3 sessions in one week.

## 2. Export

**Built,** as two items of the More menu.

**Rules.** As `docs/backlog/export.md`. A CSV of sessions with fixed column names, and a JSON with schema version, model version, settings, sessions and readings. The person picks the place in the system's file dialog. Every estimated value carries its evidence label.

**Done when** a test reads an exported JSON back and finds every session and setting equal.

## 3. Daily summary with figures

**Built,** as `summarize`, which judges one charge and a day by the same rule: the highest temperature first, then half an hour at 40 °C or more, then two hours at 90 percent or more. Times say "about" when a sampled session is part of them.

The card shows from the second charge of a day on, because one charge has its own card. The list of charges marks each charge in place of a verdict for the day.

**Done when** a unit test of `summarize` covers a day with one monitored and one sampled session.

## 4. The Now screen off the charger

**Built,** by the rules of `ui-ux specs.md` section 7.3.

**Done when** a screen test shows the on-battery layout with a last charge, and with none.
