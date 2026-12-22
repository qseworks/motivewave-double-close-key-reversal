# Double-Close Key Reversal for MotiveWave

[**Download the v1.0.0 JAR**](https://github.com/qseworks/motivewave-double-close-key-reversal/releases/download/v1.0.0/double-close-key-reversal.jar) · [Release notes and checksum](https://github.com/qseworks/motivewave-double-close-key-reversal/releases/tag/v1.0.0) · [Installation](#add-it-to-a-chart)

This MotiveWave study marks Jeffrey Kennedy’s **Double-Close Key Reversal (DCKR)** and its **outside-bar combination** when the reversal bar closes. Each qualifying bar gets one classification. You can customize markers and enable alerts separately for each direction and variant.

![Four synthetic three-bar examples. Teal markers sit below bullish reversals and coral markers above bearish reversals. Triangles mark standard reversals and diamonds mark outside combinations.](docs/examples.png)

The chart uses [synthetic examples](fixtures/examples.csv) and MotiveWave’s marker renderer. The two bullish examples close at 104 after closes of 101 and 99. Both make a lower low. Only the right-hand example also breaks the middle bar’s high of 108.

## Add it to a chart

1. Download [double-close-key-reversal.jar](https://github.com/qseworks/motivewave-double-close-key-reversal/releases/download/v1.0.0/double-close-key-reversal.jar) from the [v1.0.0 release](https://github.com/qseworks/motivewave-double-close-key-reversal/releases/tag/v1.0.0) or [build it locally](#build-and-test). The prebuilt JAR is ready to import.
2. Open **Study → All Studies → Import** and select the JAR. See MotiveWave’s [custom study instructions](https://docs.motivewave.com/knowledge-base/study/add-a-custom-study).
3. Choose **Study → qseworks → Double-Close Key Reversal (DCKR)** in the local build. For the published v1.0.0 JAR, search for **DCKR** in **All Studies**. Add it to a price chart.
4. Under **General → Patterns → Show**, choose **Both** (default), **Standard only (non-outside)** or **Outside only**. An outside combination appears once in Both mode and is excluded in Standard only.
5. Customize the four shapes, sizes, colors and visibility under **Markers**. In **Signals**, enable only the alerts you want. Hiding a marker leaves its signal available. Changing the mode filters markers, signals and the exported code together.

| Qualifying bar | Default marker | DCKR code |
| --- | --- | ---: |
| Bullish standard | Teal triangle below the low | +1 |
| Bearish standard | Coral triangle above the high | −1 |
| Bullish outside | Teal diamond below the low | +2 |
| Bearish outside | Coral diamond above the high | −2 |

Hover over a marker for the signal name. Zero means no selected pattern, including bars still forming or with insufficient history. The codes, exclusive display modes and marker styles are study design choices.

## What qualifies

Use three completed bars. Let **A** be the older bar, **B** its successor and **C** the reversal candidate. Only A’s close matters.

| Direction | Required extreme | Required close |
| --- | --- | --- |
| Bullish | C low < B low | C close > A close and C close > B close |
| Bearish | C high > B high | C close < A close and C close < B close |

A qualifying C is the **outside-bar combination** if its high is above B’s high **and** its low is below B’s low. All comparisons are strict. A tie on the required extreme or either close fails. A tie on the opposite extreme can still give a standard DCKR. An outside bar that clears only one close fails.

The calculation ignores the opens and candle body colors. It applies no trend filter, wave count or later-bar confirmation. Kennedy discusses subsequent closes beyond the reversal bar separately as evidence of follow-through. The marker identifies the price pattern at C’s close. It cannot establish that a trend has reversed. This study has no order or account logic.

## Alert behavior

- Initial history, backfills, recalculation and settings edits redraw the chart silently. Corrections can change historical markers.
- A new completed bar can raise one enabled signal through MotiveWave’s close callback. The signal value is the closing price. The study skips alerts while the platform loads data.
- Live and replay clocks are tracked separately. Rewinding hides future markers. Running forward over previously processed closes in the same replay restores markers silently. A later new close is eligible again.
- The study remembers the latest processed close in memory for the current symbol, bar size and session filter. A fresh study instance starts with its own history baseline. There is no persistent alert log.

## Build and test

Use **JDK 25 or later** with `java`, `javac`, `javap` and `jar` on the path. The script targets Java 25 and defaults to the standard macOS MotiveWave installation. It never copies anything to the extensions folder.

```sh
./build.sh
```

The default run compiles the study, packages it, tests that exact JAR and writes `dist/double-close-key-reversal.jar`. A fresh illustration appears in `build/examples.png`. The script uses the installed SDK and desktop support libraries locally. These dependencies are excluded from the deliverables.

- Set `MW_HOME` to the application’s Contents directory if it is elsewhere. Tests expect the `Java` and `javafx` directories below it.
- For a build with only the SDK, run `MW_SDK=/path/to/mwave_sdk.jar ./build.sh build`. This skips the tests.
- Some desktop SDK builds lack nested-class metadata for `Enums`. The script detects that format and uses the corresponding binary type names in a temporary source copy.

### Verification

Before the menu change, **MotiveWave 7.1.7** loaded the study from its extensions folder. All three modes matched an independent calculation on 149 completed daily bars. The sample included 5 standard reversals, 18 outside combinations and 126 bars with no pattern. The test covered historical calculations. Live notification delivery and alert timing on a live chart remain unverified.

**Offline tests** use JDK 26 targeting Java 25. The discovery test opens the JAR with the installed SDK first on the classpath, checks the `qseworks` menu, other study metadata and descriptors, and rejects unexpected contents. The classifier checks 6,145 cases, including a five-price grid, strict boundary ties and invalid data.

The callback tests exercise all six fixtures in each mode, loading and corrections, repeated and provisional closes, marker settings, replay, and independent signal handling. They supply synthetic data and a test-only settings adapter over the SDK’s `SettingsBase` because desktop theme initialization requires an open workspace. The SDK lays out and draws the four markers in the illustration.

### Check the study in replay

Use a temporary offline chart and local notifications only.

1. Load at least three bars, add the study, and confirm that history draws without a burst of alerts.
2. Compare each marked bar with its two predecessors. Switching between the two single-variant modes should divide the markers seen in Both with no overlap.
3. Replay through a qualifying bar. Check for no marker while it forms, one marker and one enabled signal at the close, then no duplicate after a rewind and second pass.
4. Change a marker color, disable that marker and reload the chart. Check for stale figures or extra notifications. Close the temporary chart without saving changes to a shared workspace.

## References

**Pattern definitions** from Jeffrey Kennedy, Elliott Wave International

- “A Simple And Effective Price-Bar Pattern,” *The Trader’s Classroom Collection*, Vol. 6, March 2010, printed pp. 13–14, charts 1–2. See p. 15 for follow-through.
- “Double Close Key Reversal Outside Bar Combination,” *Trader’s Classroom*, May 21, 2012.
- “A Few Important Keys,” *Trader’s Classroom*, April 17, 2018.
- “I Like Simple,” *Trader’s Classroom*, December 28, 2021.

**MotiveWave documentation**

- [Official SDK index](https://motivewave.com/llms.txt) and [SDK Programming Guide v1.6](https://www.motivewave.com/sdk/MotiveWave_SDK_Programming_Guide.md), particularly chapters 2, 5, 6, 11 and 12.
- [Study callbacks and descriptors](https://www.motivewave.com/sdk/api/study.md), [chart drawing](https://www.motivewave.com/sdk/api/draw.md), [DataContext and DataSeries](https://www.motivewave.com/sdk/api/common.md) and [Signals](https://docs.motivewave.com/user-guide/sdk-programming-guide/signals).
