# Scroll insights

The History screen compares the mean number of recorded scrolls per day in the last seven completed calendar days with the preceding seven. Today is excluded because it is incomplete. Missing dates are unknown and excluded, which can bias the averages toward days with recorded activity. A percentage is shown only with at least three recorded days in each window and a nonzero prior mean.

The percentage is `(recent mean − prior mean) / prior mean × 100`. Both comparison bars share a zero and the same scale. A suggested limit is 90% of the recent mean, rounded down to a whole scroll, with a minimum of one. It is offered after three recorded completed days and only when below the existing limit. The 10% step is a product heuristic users can choose to try. It has no validated predictive meaning. The app never changes a limit without confirmation.

Snooze reasons are self-reported, cumulative counts. When one reason leads without a tie and there are at least three logs, the screen offers a matching if–then plan. Watch duration is the device's tracked duration. Avoided scrolls and time saved cannot be inferred from a daily cap alone.

## Research informing the design

- [Biedermann, Schneider and Drachsler, systematic review](https://doi.org/10.1111/jcal.12581) found variable effects and low confidence in much of the digital self-control evidence. Awareness-only approaches were often weak.
- [Zimmermann and Sobolev, randomized field experiment](https://pubmed.ncbi.nlm.nih.gov/36577008/) found a gradual reduction with self-set goals and a more immediate reduction with grayscale. The study found no immediate causal improvement in well-being or academic performance.
- [Olson et al., randomized nudge intervention](https://pubmed.ncbi.nlm.nih.gov/35600564/) reported reduced problematic use and screen time for a package of strategies. Individual contributions cannot be isolated from that result.
- [2026 systematic review and meta-analysis](https://www.frontiersin.org/journals/public-health/articles/10.3389/fpubh.2026.1933595/full) found substantial heterogeneity and an inconclusive overall estimate. Results should be interpreted cautiously.

These studies inform the combination of feedback and optional actions. They do not validate ScrollBuddy or its suggested percentage.

## Patterns and personal experiments

The History card uses the last seven completed calendar days. It shows the median and interpolated 25th–75th percentiles after three recorded days. These describe the middle of the observed distribution. A wide interval indicates more variation. Days below the current limit use a strict `<` comparison and apply today's limit to historical counts. Platform shares use total scroll counts. Tracked duration is summed only for days with a positive saved duration and a daily count row. Coverage is displayed because detection can miss sessions.

Week rhythm compares weekday and weekend daily means over the last 28 completed days, requiring at least three recorded days in each group. A difference of at least one scroll suggests a possible time to plan a pause. This is a descriptive prompt. Weekdays and weekends can differ for many reasons.

An optional experiment saves the recent mean and its coverage when the user chooses a target and an if–then plan. It starts tomorrow and lasts seven calendar days. The result reports recorded full days, their mean, and days at or below the target. A comparison requires three recorded days in both periods. Missing days remain unknown. The seven-day pace shown is arithmetic under the stated target or baseline, with no forecast of saved time. Experiments leave the app limit unchanged and cannot establish causality.

## Additional research

- [Wellspent randomized trial](https://pubmed.ncbi.nlm.nih.gov/41950504/) found reduced time on a user-selected problematic app in a small three-week trial. Several other outcomes did not significantly improve.
- [Digital strategies randomized field experiment](https://journals.sagepub.com/doi/10.1089/cyber.2022.0027) examined goals and grayscale. It found no immediate causal effect on subjective well-being or academic performance.
- [Implementation intentions meta-analysis](https://doi.org/10.1080/10463283.2024.2334563) supports specific if–then plans across varied goals. Its findings do not establish the effect of this app's experiment.
- [NIST percentile guidance](https://itl.nist.gov/div898/handbook/prc/section2/prc262.htm) explains percentile interpretation and notes that estimation conventions differ.
