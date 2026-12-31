# Model Documentation

Battery Lumen uses a state-time stress model.

Stress thresholds:

- Under 35 C: good
- 35 to 39.9 C: normal
- 40 to 44.9 C: high stress
- 45 C and above: severe stress
- On the charger, 43 C and above at 90 percent or more: severe stress
- Under 80 percent on the charger: good
- 80 percent and above on the charger: normal
- 60 minutes at 90 percent or more on the charger: high stress
- 95 percent and above on battery: normal
- On the charger, 35 C and above at 90 percent or more: high stress

The level alone is normal stress at most, because every full charge passes 90 percent. Wear near full comes with the hours spent there.

The charger rules hold while a charger is connected, also when the phone has paused the charge.

Heat already taken in the session counts by time, not by one peak reading:

- 30 minutes at 40 C or more: normal
- 10 minutes at 43 C or more: high stress
- 3 minutes at 45 C or more: severe stress
- 10 minutes at 40 C or more with 85 percent or more: high stress
- 3 minutes at 43 C or more with 90 percent or more: severe stress

Time counts only between two readings that both meet the condition. One reading alone adds no time.

A high charge rate counts together with cold, heat or a high level. The rate is the current divided by the capacity, so 1 C-rate would fill the battery in an hour. It needs a running charge, a plausible current and a known capacity:

- 0.5 C-rate or more below 10 C: high stress
- 0.5 C-rate or more below 15 C at 80 percent or more: high stress
- 1.5 C-rate or more at 35 C or more: high stress
- 1 C-rate or more at 85 percent or more: normal

The temperature in these rules is the present one, when it is plausible. Without it, only the level and the times of the session count. The average temperature of a session is weighted by time, because the open app reads far more often than the background job.

A session lasts while a charger is connected. It ends at the first reading on battery, or after 45 minutes without a reading. A session whose readings are at most 2 minutes apart is monitored; any other is sampled. A sampled session shows its times as approximate and gives no charge rate per band.

Useful session gate, the one rule for both the session list and the health estimate:

- The charge has ended
- Charge counter reported at the start and at the end, and it increased
- Gain at least 30 percent
- Duration at least 10 minutes
- Not wireless
- Max temperature below 45 C and average temperature below 43 C, when known
- Measured capacity between 1,000 and 20,000 mAh, and between 40 and 120 percent of the design capacity when it is set

Capacity is the median of the newest 5 useful sessions, or of fewer while there are not 5 yet. Its range needs 3. Older sessions count only for the trend, so the figure follows a battery that wears down. Before the first useful session it is the charge counter divided by the level, read at a level of 50 percent or more. Health percent is the capacity divided by the design capacity.

The trend compares the oldest useful sessions with the newest: a tenth of them at each end, and at least 5, or half of them when there are fewer than 10. A lower trend names the time between the middles of the two ends, and a stable one the whole time from the first like session to the last. Only like sessions count: an average temperature within 5 C and a middle level within 15 percent of the recent sessions. It needs 6 of them over 60 days or more. The trend is lower when the median fell 4 percent or more and both quartiles fell too, noisy when the middle half of either end spreads over more than 10 percent, and stable otherwise.

A health figure is in doubt, and gets no verdict, in these cases. The limits are provisional until the gauge test:

- 98 to 102 percent of the design capacity after 200 cycles or more: the gauge probably does not track wear, and the percent is hidden
- above 110 percent: the design capacity is probably wrong
- under 60 percent with fewer than 200 cycles, or an unknown count: the design capacity is probably wrong

The verdict comes from the range: 80 percent and above holds its charge well, 70 to 79 percent is worn, and under 70 percent is very worn. A range that crosses a line gets the milder word, and one that crosses 80 percent is called nearly worn.

A signal is not plausible outside these limits: temperature -30 to 90 C, voltage 2,500 to 10,000 mV, current 5,000 to 20,000,000 µA (zero is plausible while no charge flows), and a charge counter above 0 whose capacity, from a level of 50 percent on, is 1,000 to 20,000 mAh. A current that is not plausible does not count for the advice about fast charging. A temperature that is not plausible counts as none, and only the Info screen says why.

One rule judges what was hard on the battery in a charge and in a day of charging, and the first that applies counts: 43 C or more, 30 minutes at 40 C or more, 40 C or more, 120 minutes at 90 percent or more.

The alarm rings when the level passes the alarm level. An alarm set at or below the present level stays silent. The heat warnings come at 40 C, at 43 C, and after 30 minutes at 35 C or more with 90 percent or more, each at most once in a charge.

Time to target adds up the time for each percent still to gain. The rate for a percent comes from the session's own rate in that charge band (0-80, 80-85, 85-90, 90-95, 95-100), then from this device's finished sessions with the same charger and temperature band, then from the session's overall rate.

The engine reads battery level, charging state, plug type, temperature, and voltage/current/charge counter when available.
It outputs the stress, its one reason, the action, and the time to the alarm level and to full.

The actions are the values of `DecisionAction`. Off the charger there is none, except to cool a hot phone. At the alarm level or above, a charge with normal or good stress gets "Unplug when it suits you".

Measured means device reading. Estimated means derived from measured values. Inferred means model judgment. Experimental stays out of primary advice.
