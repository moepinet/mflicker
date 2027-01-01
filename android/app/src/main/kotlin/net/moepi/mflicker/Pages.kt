package net.moepi.mflicker

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.ceil

private val quiet = Color(0xFF98989F)
private val green = Color(0xFF30D158)

val Assessment.Level.color get() = when (this) {
    Assessment.Level.NONE -> Color.Gray
    Assessment.Level.GREEN -> green
    Assessment.Level.YELLOW -> Color(0xFFFFD60A)
    Assessment.Level.ORANGE -> Color(0xFFFF9F0A)
    Assessment.Level.RED -> Color(0xFFFF453A)
}

private fun number(format: String, value: Double) = format.format(Locale.ROOT, value)
private fun day(date: LocalDateTime) = date.format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT))

@Composable
fun HomePage(store: ResultStore, message: String?, onStart: () -> Unit, onShare: () -> Unit, open: (Page) -> Unit) = Page("mFlicker", {
    if (store.results.isNotEmpty()) TextButton(onShare) { Text("Share") }
    TextButton({ open(Page.About) }) { Text("About") }
}) {
    Block {
        Text(buildAnnotatedString {
            append("Look at the red dot. It is steady at first. ")
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("Tap anywhere as soon as you see it flicker.") }
            append(" If you see no flicker, do nothing.")
        })
        Note("${Estimator.RUNS_PER_TEST} flickers, a bit more than a minute. Always use the same screen, the same room light, and about 40 cm of distance. Turn off Night Light, adaptive color, and adaptive brightness.")
        Note("Flickering light can trigger seizures in people who are sensitive to it. Stop if anything feels odd.")
        Button(onStart, Modifier.fillMaxWidth()) { Text("Start", fontWeight = FontWeight.SemiBold) }
        TextButton({ open(Page.Guide) }) { Text("Instructions") }
    }
    message?.let { Block { Text(it, color = Assessment.Level.ORANGE.color) } }
    if (store.results.size >= 2) Block("Course") { Course(store) }
    if (store.results.isNotEmpty()) {
        Block("All tests") {
            for (result in store.results.asReversed()) {
                val assessment = store.assessment(result)
                Row(Modifier.fillMaxWidth().clickable { open(Page.Result(result)) }.padding(vertical = 8.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                    Dot(assessment.level)
                    Text(day(result.date), Modifier.weight(1f))
                    assessment.difference?.let { Text(number("%+.1f", it), color = quiet) }
                    Text(number("%.1f Hz", result.threshold), fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Block {
            TextButton(onShare) { Text("Share all results …") }
            TextButton({ open(Page.Send) }) { Text("Send results to the developer …") }
            Note("The mail to the developer is optional, and you send it yourself.")
        }
    }
}

/** What to do, how often, and what the colors mean. Shown at the first start, and again with the button on the first page. */
@Composable
fun GuidePage(isFirstStart: Boolean, onDone: () -> Unit) = Page(if (isFirstStart) "Welcome to mFlicker" else "Instructions", {}) {
    Block("Before you start") {
        Text("Flickering light can trigger seizures in people who are sensitive to it. Do not use the app if this could apply to you, and stop if anything feels odd.", color = Assessment.Level.ORANGE.color)
    }
    Block("Get ready") {
        Text("Sit down in a quiet place, always with about the same light in the room. Wear your glasses if you need them.")
        Text("Hold the phone about 40 cm away. That is about the length of your forearm and hand.")
        Text("Turn off Battery Saver, Night Light, adaptive color, and adaptive brightness. The app sets the brightness itself.")
    }
    Block("The test") {
        Text("Look at the red dot. It is steady at first.")
        Text("Tap anywhere as soon as you see it flicker.", fontWeight = FontWeight.Bold)
        Text("If you see no flicker, do nothing. That is normal: some flickers are too fast for everyone.")
        Text("There are ${Estimator.RUNS_PER_TEST} flickers. It takes a bit more than a minute.")
    }
    Block("How often") {
        Step("First week:", "once a day, on days when you feel as usual. After ${Assessment.RESULTS_NEEDED} reliable tests, the app knows your usual value.")
        Step("After that:", "once a day, or at least once a week, best at about the same time of day.")
        Text("More than one test a day is fine. Take a break in between, because tired eyes change the value.")
        Text("If a test was not reliable, repeat it once in a quiet moment.")
        Note("These are practical suggestions, not medical advice.")
    }
    Block("What the result means") {
        Text("The result is a frequency in Hz. Above it, flickering light looks steady to you. Compare it only with your own values from this phone.")
        Text("The color shows how far you are below your usual value: green is close to it, red is far below.")
        Text("One low value alone says little. Being tired is enough to lower it. Repeat the test later.")
    }
    Block { Text("mFlicker is not a medical device. If you feel unwell, get medical help, whatever the app shows.") }
    Button(onDone, Modifier.fillMaxWidth()) { Text(if (isFirstStart) "I have read this" else "Done", fontWeight = FontWeight.SemiBold) }
}

/** Overview of one test: the rough assessment, the value, and every single flicker. */
@Composable
fun ResultPage(result: TestResult, assessment: Assessment, onShare: () -> Unit, onDelete: () -> Unit, onBack: () -> Unit) = Page(day(result.date), {
    TextButton(onShare) { Text("Share") }
    TextButton(onBack) { Text("Done") }
}) {
    var asksDelete by remember { mutableStateOf(false) }
    Block {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Dot(assessment.level)
            Text(assessment.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        Text(assessment.text)
        Note("A rough comparison with your own earlier tests, not a diagnosis.")
    }
    Block("Value") {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(number("%.1f Hz", result.threshold), fontSize = 44.sp, fontWeight = FontWeight.SemiBold)
            Text(number("± %.1f", result.uncertainty), Modifier.padding(bottom = 8.dp), quiet, fontSize = 20.sp)
        }
        Fact("Reaction time", "${result.reaction} ms")
        Fact("Taps without flicker", "${result.falseTaps}")
        Fact("Clear flickers missed", "${result.missedEasy}")
    }
    if (result.runs.isNotEmpty()) Block("All ${result.runs.size} flickers") {
        Flickers(result)
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) { Text("● Seen", color = green); Text("✕ Not seen", color = quiet) }
        Note("The line is your value: you see slower flicker below it and no flicker above it.")
    }
    TextButton({ asksDelete = true }) { Text("Delete this test …") }
    if (asksDelete) AlertDialog({ asksDelete = false }, { TextButton(onDelete) { Text("Delete") } },
        dismissButton = { TextButton({ asksDelete = false }) { Text("Cancel") } }, text = { Text("Delete the test of ${day(result.date)}? This cannot be undone.") })
}

/** What the test measures, how to do it, and what happens to the results (nothing leaves the phone). */
@Composable
fun AboutPage(mail: Mail, onBack: () -> Unit) = Page("About mFlicker", { TextButton(onBack) { Text("Done") } }) {
    Block("What it measures") {
        Text("A light that flickers fast enough looks steady. The frequency at which this happens is called the critical flicker frequency. It differs from person to person, and for one person it changes a little from day to day, for example when they are tired.")
        Text("mFlicker finds this frequency for you: a red dot starts to flicker at a random moment, and you tap when you see it. After ${Estimator.RUNS_PER_TEST} flickers you get a value in Hz.")
    }
    Block("How to get useful values") {
        Text("Always use the same phone, the same room light, and about 40 cm of distance. Turn off Night Light, adaptive color, and adaptive brightness.")
        Text("Compare only your own values from the same phone. The numbers are not comparable with those of other people, of other phones, or of devices in a clinic.")
        Text("After ${Assessment.RESULTS_NEEDED} reliable tests, the app compares each new value with your usual one: the value that a quarter of your reliable tests of the last 90 days exceed.")
    }
    Block("Colors") {
        for ((level, meaning) in listOf(
            Assessment.Level.GREEN to "less than 2 Hz below your usual value", Assessment.Level.YELLOW to "2 to 3 Hz below",
            Assessment.Level.ORANGE to "3 to 4 Hz below", Assessment.Level.RED to "4 Hz or more below",
            Assessment.Level.NONE to "no comparison yet, or not reliable",
        )) Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) { Dot(level); Text(meaning) }
        Note("These limits are reasoned guesses, not taken from a study.")
    }
    Block("Warning") {
        Text("Flickering light can trigger seizures in people who are sensitive to it. Do not use the app if this could apply to you, and stop if anything feels odd.")
        Text("mFlicker is not a medical device. It does not diagnose anything, and it does not replace a doctor.")
    }
    Block("Privacy") {
        Text("mFlicker collects no data on its own.", fontWeight = FontWeight.Bold)
        Text("There is no account, no advertising, no analytics, and no tracking. The app has no permission to use the internet, so it cannot send anything by itself.")
        Text("Your results are stored only on this phone, in a private file of the app. They are not copied to a cloud backup. They go to someone else only if you send them yourself: with the share button to whoever you choose, or as a mail to the developer. The mail is optional, and the app shows before what is in it.")
        Text("Open a test to delete it. If you delete the app, all results are deleted as well.")
    }
    Block { Fact("Version", mail.version); Fact("Developer", "Stephan Günther") }
}

/** Says what is in the mail and who gets it, before the mail opens. */
@Composable
fun SendPage(store: ResultStore, mail: Mail, onBack: () -> Unit) = Page("Send Results", { TextButton(onBack) { Text("Close") } }) {
    var hasNoMail by remember { mutableStateOf(false) }
    Block("Optional") { Text("The app works the same if you never do this. Nothing is sent until you tap Send in the mail yourself, and only this one mail is sent.") }
    Block("The mail contains") {
        Text((if (store.results.size == 1) "your test" else "all ${store.results.size} tests") + " with date, time, value, and answers")
        Fact("Random app ID", mail.appID)
        Fact("Phone and app", "${mail.model}, ${mail.version}")
        Text("your mail address, because you are the sender")
    }
    Block("Who gets it, and what for") {
        Text("Stephan Günther, the developer (${Mail.ADDRESS}). He uses the results only to check and improve the test. He does not pass them on, and he deletes them if you ask him by mail.")
    }
    Button({ hasNoMail = !mail.open(store) }, Modifier.fillMaxWidth()) { Text("I agree, open the mail") }
    if (hasNoMail) Text("No mail app was found. You can use the share button on the first page instead.", color = Assessment.Level.ORANGE.color)
}

@Composable
private fun Page(title: String, actions: @Composable () -> Unit, content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), Arrangement.spacedBy(16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            actions()
        }
        content()
    }

@Composable
private fun Block(title: String? = null, content: @Composable ColumnScope.() -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    title?.let { Text(it, Modifier.padding(start = 16.dp), quiet, style = MaterialTheme.typography.titleSmall) }
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(16.dp), Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable
private fun Step(start: String, text: String) = Text(buildAnnotatedString { withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(start) }; append(" $text") })

@Composable
private fun Note(text: String) = Text(text, color = quiet, style = MaterialTheme.typography.bodySmall)

@Composable
private fun Fact(name: String, value: String) = Row(Modifier.fillMaxWidth()) { Text(name, Modifier.weight(1f)); Text(value, color = quiet) }

@Composable
private fun Dot(level: Assessment.Level) = Box(Modifier.size(14.dp).run {
    if (level == Assessment.Level.NONE) border(2.dp, level.color, CircleShape) else background(level.color, CircleShape)
})

/** All values over time, each with the color of its assessment. */
@Composable
private fun Course(store: ResultStore) {
    val seconds = store.results.map { it.date.toEpochSecond(ZoneOffset.UTC).toDouble() }
    val span = (seconds.last() - seconds.first()).coerceAtLeast(1.0)
    val levels = store.results.map { store.assessment(it).level.color }
    Chart(store.results.map { it.threshold }, 3.0) { y ->
        val points = store.results.mapIndexed { i, r -> Offset((0.03f + 0.94f * ((seconds[i] - seconds.first()) / span).toFloat()) * size.width, y(r.threshold)) }
        points.zipWithNext { a, b -> drawLine(Color.Gray.copy(alpha = 0.5f), a, b, 2.dp.toPx()) }
        points.forEachIndexed { i, p -> drawCircle(levels[i], 5.dp.toPx(), p) }
    }
}

/** Every flicker of one test in its order, and the value as a line. */
@Composable
private fun Flickers(result: TestResult) = Chart(result.runs.map { it.frequency } + result.threshold, 2.0) { y ->
    drawLine(Assessment.Level.RED.color, Offset(0f, y(result.threshold)), Offset(size.width, y(result.threshold)), 1.5.dp.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())))
    result.runs.forEachIndexed { i, run ->
        val p = Offset((i + 0.5f) / result.runs.size * size.width, y(run.frequency))
        val r = 4.dp.toPx()
        if (run.seen) drawCircle(green, r, p) else {
            drawLine(quiet, p + Offset(-r, -r), p + Offset(r, r), 2.dp.toPx())
            drawLine(quiet, p + Offset(-r, r), p + Offset(r, -r), 2.dp.toPx())
        }
    }
}

/** An empty chart with lines every 5 Hz. [draw] gets a function that turns Hz into a height on the canvas. */
@Composable
private fun Chart(values: List<Double>, margin: Double, draw: DrawScope.((Double) -> Float) -> Unit) {
    val measurer = rememberTextMeasurer()
    val low = values.min() - margin
    val high = values.max() + margin
    Row {
        Canvas(Modifier.weight(1f).height(190.dp)) {
            val y = { hz: Double -> ((high - hz) / (high - low)).toFloat() * size.height }
            for (hz in generateSequence(ceil(low / 5) * 5) { it + 5 }.takeWhile { it <= high }) {
                drawLine(Color.DarkGray, Offset(0f, y(hz)), Offset(size.width, y(hz)), 1f)
                drawText(measurer.measure("${hz.toInt()}", TextStyle(quiet, 12.sp)), topLeft = Offset(size.width + 6.dp.toPx(), y(hz) - 8.sp.toPx()))
            }
            draw(y)
        }
        Text("Hz", Modifier.padding(start = 24.dp), quiet, fontSize = 12.sp)
    }
}
