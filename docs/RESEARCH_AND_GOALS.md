# Research and goal design

## Evidence and scope

* [Zimmermann and Sobolev, Digital Strategies for Screen Time Reduction (2023)](https://journals.sagepub.com/doi/full/10.1089/cyber.2022.0027): a field experiment with 112 participants compared grayscale, self-set time limits and self-monitoring. Goal setting produced a smaller, more gradual reduction than grayscale. The study did not find an immediate improvement in subjective well-being or academic performance. It studied phone time, not Reel counts.
* [Persuasive strategies in digital interventions to combat internet addiction: a systematic review](https://pubmed.ncbi.nlm.nih.gov/39708668/): identifies goal setting, action planning, task reduction and tailored prompts as promising design strategies. It does not establish an optimal reduction size or schedule.
* [Plackett et al., The Impact of Social Media Use Interventions on Mental Well-Being (2023)](https://www.jmir.org/2023/1/e44922): results varied across 23 studies, and none received a strong overall quality rating. Reducing usage should not be presented as a guaranteed mental health benefit.
* [Android Auto Backup documentation](https://developer.android.com/identity/data/autobackup): backup and device transfer can behave differently across manufacturers. Explicit extraction rules supplement the backup setting.
* [Android custom accessibility views](https://developer.android.com/guide/topics/ui/accessibility/views/custom-views): apps expose different accessibility hierarchies. A stable video identifier is not always available to a service.

The step size and interval in ScrollBuddy are user choices, not clinically validated thresholds. These sources do not establish that reducing by 100 clips a day is best for everyone.

## Design and behavior

The dashboard offers an optional combined goal plan. Its starting point is the current daily limit. Choose a final goal, a reduction in clips and an interval of 1–30 local calendar days. For example, a limit of 1,000, a step of 100 and an interval of one day gives 1,000 today, 900 tomorrow and 800 the following day, stopping at the chosen floor. Days without use still advance the plan. Pause freezes the schedule; resume shifts it by the number of paused calendar days. Stop keeps today's limit. Changing the combined limit manually stops the plan. Per-app and time limits remain independent.

The existing shield uses the effective combined limit when enabled. Dashboard checkpoints suggest a pause without adding notifications or blocking. History's suggested limit remains available when no plan is active. Recorded daily goals are used for streaks and day labels; records from before goal snapshots use the limit at the first subsequent change because their original goals cannot be recovered.

## Review findings and future opportunities

* Two YouTube paths could count the same transition: a raw scroll handler and a settled-page tracker. The raw path was removed so the tracker owns counting. Accessibility titles can still be missing, duplicated or change across app versions; exact counts require device validation.
* The island was hidden on every non-Shorts/Reels tab. It now stays visible across Instagram and YouTube tabs when enabled, while counting remains limited to short form. It still yields to the break shield and entry card and hides outside the target apps. The default position is centered below the status bar; dragging saves the position.
* Applying today's limit to every past day changed historical streaks whenever the limit changed. Daily snapshots now preserve goals for newly recorded days.
* Android backup was enabled despite the local-only design. Cloud backup and transfer exclusions were added, and the disclosure now describes temporary inspection of visible labels. User-initiated CSV export remains available.
* Clearing local data previously left the separate history experiment preferences behind. The clear action now removes those too.
* Further work: offer optional user-chosen break reminders with a frequency cap, evaluate the accessibility of custom charts with TalkBack, and validate tab detection and fast swipes across app versions and devices. These ideas need usability or device evidence before adding more interruptions.
