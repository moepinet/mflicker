# mFlicker

An iPhone app that measures the critical flicker frequency: the frequency in Hz above which a flickering light looks
steady. It needs no extra hardware, only an iPhone with a 120 Hz display (ProMotion). It is made for comparing one person's own
values over many days.

## Why a flicker test

The flicker test is used to diagnose hepatic encephalopathy (HE), a disorder of the brain caused by liver disease. With HE,
flickering light looks steady at a lower frequency than usual. Doctors use the test together with other findings, above all
for mild forms that are easy to miss (Kircheis et al.,
[Critical flicker frequency for quantification of low-grade hepatic encephalopathy](https://pubmed.ncbi.nlm.nih.gov/11826409/),
Hepatology 2002). The value also falls for other reasons, for example when a person is tired.

Clinics use special devices with their own light source for this. mFlicker brings the same kind of test to a phone, so that it
can be repeated every day.

> [!IMPORTANT]
> **This app is not validated as a medical tool.** It has not been compared with a clinical device, so it cannot confirm or
> rule out HE.

## Privacy and safety

**mFlicker collects no data on its own.** No account, no advertising, no analytics, no tracking, and no internet
connection. The results stay on the phone, unless you send them yourself, see [PRIVACY.md](PRIVACY.md).

**Warning:** flickering light can trigger seizures in people who are sensitive to it. mFlicker is not a medical device.
It does not diagnose anything, and it does not replace a doctor. Limits from clinics (for example 39 Hz) do not apply to
its values, because the light and the procedure are different.

## The test

One test has 14 flickers and takes a bit more than a minute. The dot is steady. After a random wait (1.5 to 6 s, cannot
be guessed) it flickers for 1.8 s. A tap anywhere means "seen". After each answer the app estimates the threshold and
shows the next flicker right there. Every fourth flicker is 6 Hz slower and should be easy to see.

At the end you see the value with its uncertainty, the reaction time, and every single flicker. With invented observers the
result scatters by 0.4 to 0.9 Hz around the true value (`check/main.swift`). Tests with real people have not been done yet.

After 5 reliable tests, the app compares each new value with the person's usual value: the one that a quarter of the reliable
tests of the last 90 days exceed. It shows the difference in Hz and a color, also in the list and in the chart:

| Color | Difference to the usual value |
|---|---|
| green | less than 2 Hz below, or above |
| yellow | 2 to 3 Hz below |
| orange | 3 to 4 Hz below |
| red | 4 Hz or more below |
| gray | fewer than 5 reliable tests before, or this test is not reliable |

A test is not reliable with 4 or more taps without flicker, 2 clear flickers missed, or an uncertainty of 1.5 Hz or more.

These limits are reasoned guesses, not taken from a study. For an invented person whose value varies by 1.2 Hz from day to
day, a normal day is green in 78 %, yellow in 14 %, orange in 5 %, and red in 1 % of the tests. A drop of 4 Hz is red in 82 %,
a drop of 5 Hz in 98 %.

## Flicker on a 120 Hz display

The brightness follows a sine wave in linear light, sampled at every picture (`Stimulus.swift`). This shows any frequency
below 60 Hz, not only the divisors of 120. The flicker fades in and out, because a sudden start would be visible by
itself. If the display misses a picture during a flicker, the run is repeated. If the display does not run at 120 Hz, the
test stops with a message.

## Results as a file

The share button sends `results.csv` with all tests, for example by AirDrop. Every line starts with date and time (local
time of the phone, `yyyy-MM-dd HH:mm:ss`). The file is also in the Files app under On My iPhone › mFlicker.

"Send results to the developer" is optional. It first shows what is sent and why, then opens a mail to mflicker@moepi.net
with the file and a random app ID. Only the user can send this mail.

## Build

Open `mFlicker.xcodeproj` in Xcode, choose your team, and run it on an iPhone. The simulator shows the app, but its timing
says nothing about a real display. The launch arguments `-robot 39 -autostart YES` let an invented observer do the test.

Check of the light and of the result, without a phone:

    cd mFlicker && swiftc -O Stimulus.swift Estimator.swift TestResult.swift Assessment.swift ../check/main.swift -o /tmp/check && /tmp/check

| File | What it does |
|---|---|
| `Stimulus.swift` | brightness of the dot at any time |
| `Estimator.swift` | picks the next frequency, computes the result |
| `Assessment.swift` | compares with earlier tests, chooses the color |
| `TestSession.swift` | order of the runs, taps, invalid runs |
| `FlickerView.swift` | draws the dot (Metal), checks the display timing |
| `TestScreen.swift`, `HomeView.swift`, `ResultView.swift`, `AboutView.swift` | screens, brightness, lists and charts |
| `ResultStore.swift` | `Documents/results.csv` on the phone |
| `SendResults.swift` | the optional mail to the developer, the random app ID |
| `PrivacyInfo.xcprivacy` | Apple's privacy manifest: no tracking |
| `appstore/` | texts and checklist for the App Store |

## License

MIT, see [LICENSE](LICENSE).
