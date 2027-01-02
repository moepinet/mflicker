# mFlicker

An app for iPhone and Android that measures the critical flicker frequency: the frequency in Hz above which a flickering
light looks steady. It needs no extra hardware, only a phone with a 120 Hz display. It is made for comparing one person's own
values over many days.

<p>
<img src="docs/home.png" width="270" alt="First page with the usual value, the course of all tests, and the list">
<img src="docs/test.png" width="270" alt="The test: a steady red dot on a black screen, which starts to flicker at a random moment">
<img src="docs/result.png" width="270" alt="Result of one test: value in Hz, uncertainty, and every single flicker">
</p>

(The values in the pictures are invented.)

| | Needs | How to get it |
|---|---|---|
| iPhone, iPad | iOS or iPadOS 18, 120 Hz display (ProMotion) | build it with Xcode, see below; not in the App Store yet |
| Android | Android 15 or later, 120 Hz display | [test version as an APK file](https://github.com/moepinet/mflicker/releases); not in Google Play yet |

**The Android version is new.** It has run in the emulator only, not on a real phone yet. If you try it, please write to
mflicker@moepi.net which phone you have and whether the test starts.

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

The app speaks English and German. It follows the language of the phone and uses English for all other languages.

At the first start, the app shows instructions: how to hold the phone, what to do, how often to test, and what the colors
mean. It suggests one test a day in the first week, and after that one a day or at least one a week. A study with a home
device used a similar rhythm: at least five tests a week for two weeks, then at least one a week
([Vutien et al. 2026](https://pubmed.ncbi.nlm.nih.gov/42893252/)). The button "Instructions" opens the page again.

At the end you see the value with its uncertainty, the reaction time, and every single flicker. With invented observers the
result scatters by 0.4 to 0.9 Hz around the true value (`check/main.swift`). Tests with real people have not been done yet.

The app compares each new value with the person's usual value. Each day with a reliable test counts once, with its
middle value. The usual value is the one that a quarter of the earlier days exceed. Only the 90 days before the day of
the test count, so tests of the same day change nothing. From the second day on, the app shows the difference in Hz. As
long as there are fewer than 5 days with reliable tests, the usual value is a first estimate: the app says how many days
are missing and shows no colors. From then on, days that are 3 Hz or more below the usual value do not count: otherwise
a long bad phase would lower the usual value and hide itself. After a change of phone, the app can learn the usual value
anew ("About"); the results stay. The colors also appear in the list and in the chart:

| Color | Difference to the usual value |
|---|---|
| green | less than 2 Hz below, or above |
| yellow | 2 to 3 Hz below |
| orange | 3 to 4 Hz below |
| red | 4 Hz or more below |
| gray | fewer than 5 days with reliable tests before, or this test is not reliable |

A test is not reliable with 4 or more taps without flicker, 2 clear flickers missed, or an uncertainty of 1.5 Hz or more.

These limits are reasoned guesses, not taken from a study. For an invented person whose value varies by 1.2 Hz from day to
day, a normal day is green in 75 to 77 %, yellow in 14 to 15 %, orange in 6 %, and red in 2 % of the tests. A drop of 4 Hz is
red in 83 %, a drop of 5 Hz in 98 %. If the value stays 4 Hz lower for 30 days, 89 % of the tests at the end are still orange or
red (`check/main.swift`).

## Flicker on a 120 Hz display

The brightness follows a sine wave in linear light, sampled at every picture (`Stimulus.swift`). This shows any frequency
below 60 Hz, not only the divisors of 120. The flicker fades in and out, because a sudden start would be visible by
itself. If the display misses a picture during a flicker, the run is repeated. If the display does not run at 120 Hz, the
test stops with a message.

What light really comes out can be measured with a second phone that films 240 pictures per second in slow motion.
"Start light check" under "About" (iPhone and iPad) first shows the steady dot, so that the exposure of the camera can
be locked on it. The first tap starts eleven steps of brightness and then eight fixed frequencies, 35 s in all. Film it
in a dark room from a tripod, with locked and short exposure, and read the original file:

    python3 check/light.py film.mov

The script compares the frequency, the strength, and the mirror image at 120 Hz minus the frequency with the wanted
values. So far it has only been checked with invented films; there, the strength is right to about 4 %. A camera cannot
see whether the display switches its light much faster than that, as many OLED displays do; this needs a light sensor.

## Results as a file

The share button sends `results.csv` with all tests, for example by AirDrop. Every line starts with date and time (local
time of the phone, `yyyy-MM-dd HH:mm:ss`). The file is also in the Files app under On My iPhone › mFlicker.

"Send results to the developer" is optional. It first shows what is sent and why, then opens a mail to mflicker@moepi.net
with the file and a random app ID. Only the user can send this mail.

## Build for iPhone

Open `mFlicker.xcodeproj` in Xcode, choose your team, and run it on an iPhone or iPad. The simulator shows the app, but its timing
says nothing about a real display. The launch arguments `-robot 39 -autostart YES` let an invented observer do the test.

Check of the light and of the result, without a phone:

    cd mFlicker && swiftc -O Stimulus.swift Estimator.swift TestResult.swift Assessment.swift LightCheck.swift ../check/main.swift -o /tmp/check && /tmp/check

| File | What it does |
|---|---|
| `Stimulus.swift` | brightness of the dot at any time |
| `Estimator.swift` | picks the next frequency, computes the result |
| `Assessment.swift` | compares with earlier tests, chooses the color |
| `LightCheck.swift` | fixed sequence for a camera in front of the display |
| `TestSession.swift` | order of the runs, taps, invalid runs |
| `FlickerView.swift` | draws the dot (Metal), checks the display timing |
| `GuideView.swift` | the instructions, shown at the first start |
| `Localizable.xcstrings` | the German texts; the English ones are in the code |
| `TestScreen.swift`, `HomeView.swift`, `ResultView.swift`, `AboutView.swift` | screens, brightness, lists and charts |
| `ResultStore.swift` | `Documents/results.csv` on the phone |
| `SendResults.swift` | the optional mail to the developer, the random app ID |
| `PrivacyInfo.xcprivacy` | Apple's privacy manifest: no tracking |
| `appstore/` | texts and checklist for the App Store |

## License

MIT, see [LICENSE](LICENSE).

## Build for Android

The app is in the folder `android/`. It has the same test, the same calculation, and the same file format as the iPhone app.
It does not have the permission to use the internet. With JDK 21 and the Android SDK (platform 37.2):

    cd android && ./gradlew assembleDebug

The launch options `--ef robot 39 --ez autostart true` of `adb shell am start -n net.moepi.mflicker/.MainActivity` let an
invented observer do the test. `check/Check.kt` checks the light, the result, and the whole order of a test without a phone.

| File | What it does |
|---|---|
| `Stimulus.kt`, `Estimator.kt`, `Assessment.kt`, `TestSession.kt` | the same as the Swift files above |
| `TestResult.kt` | one test, and the format of `results.csv` |
| `FlickerView.kt` | draws the dot (OpenGL), checks when each picture really appeared |
| `MainActivity.kt`, `Pages.kt` | screens, brightness, lists and charts |
| `res/values/strings.xml`, `res/values-de/strings.xml` | the English and the German texts |
| `ResultStore.kt` | the file on the phone, the share button, the optional mail to the developer |
