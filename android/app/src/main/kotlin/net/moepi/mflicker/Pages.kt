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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import kotlin.math.abs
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

/** For the screen, with the decimal sign of the phone. The file results.csv always has a point. */
private fun number(format: String, value: Double) = format.format(Locale.getDefault(Locale.Category.FORMAT), value)
private fun day(date: LocalDateTime) = date.format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT))

@Composable
fun HomePage(store: ResultStore, failed: TestSession.Outcome.Failed?, onStart: () -> Unit, onShare: () -> Unit, open: (Page) -> Unit) = Page("mFlicker", {
    if (store.results.isNotEmpty()) TextButton(onShare) { Text(stringResource(R.string.share)) }
    TextButton({ open(Page.About) }) { Text(stringResource(R.string.about)) }
}) {
    Block {
        Text(bold(stringResource(R.string.home_task)))
        Note(stringResource(R.string.home_setup, Estimator.RUNS_PER_TEST))
        Note(stringResource(R.string.home_warning))
        Button(onStart, Modifier.fillMaxWidth()) { Text(stringResource(R.string.start), fontWeight = FontWeight.SemiBold) }
        TextButton({ open(Page.Guide) }) { Text(stringResource(R.string.instructions)) }
    }
    failed?.let {
        val text = when (it.reason) {
            TestSession.Reason.TOO_MANY_TAPS -> stringResource(R.string.failed_too_many_taps)
            TestSession.Reason.MISSED_PICTURES -> stringResource(R.string.failed_missed_pictures)
            TestSession.Reason.TOO_LOW -> stringResource(R.string.failed_too_low)
            TestSession.Reason.TOO_HIGH -> stringResource(R.string.failed_too_high)
            TestSession.Reason.NO_GRAPHICS -> stringResource(R.string.failed_no_graphics)
            TestSession.Reason.NO_PICTURE_TIMES -> stringResource(R.string.failed_no_picture_times)
            TestSession.Reason.SLOW_DISPLAY -> stringResource(R.string.failed_slow_display, it.hz)
        }
        Block { Text(text, color = Assessment.Level.ORANGE.color) }
    }
    val (days, usual) = store.soFar
    if (store.results.isNotEmpty() && days < Assessment.DAYS_NEEDED) Block {
        val missing = (Assessment.DAYS_NEEDED - days).let { pluralStringResource(R.plurals.days_missing, it, it) }
        Text(if (usual == null) missing else stringResource(R.string.usual_so_far, number("%.1f", usual)) + " " + missing)
    }
    if (store.results.size >= 2) Block(stringResource(R.string.course)) { Course(store) }
    if (store.results.isNotEmpty()) {
        Block(stringResource(R.string.all_tests)) {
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
            TextButton(onShare) { Text(stringResource(R.string.share_all)) }
            TextButton({ open(Page.Send) }) { Text(stringResource(R.string.send_all)) }
            Note(stringResource(R.string.send_optional))
        }
    }
}

/** What to do, how often, and what the colors mean. Shown at the first start, and again with the button on the first page. */
@Composable
fun GuidePage(isFirstStart: Boolean, onDone: () -> Unit) = Page(stringResource(if (isFirstStart) R.string.welcome else R.string.instructions), {}) {
    Block(stringResource(R.string.guide_before)) {
        Text(stringResource(R.string.guide_warning), color = Assessment.Level.ORANGE.color)
    }
    Block(stringResource(R.string.guide_ready)) {
        Text(stringResource(R.string.guide_place))
        Text(stringResource(R.string.guide_distance))
        Text(stringResource(R.string.guide_settings))
    }
    Block(stringResource(R.string.guide_test)) {
        Text(stringResource(R.string.guide_look))
        Text(bold(stringResource(R.string.guide_tap)))
        Text(stringResource(R.string.guide_none))
        Text(stringResource(R.string.guide_length, Estimator.RUNS_PER_TEST))
    }
    Block(stringResource(R.string.guide_often)) {
        Text(bold(stringResource(R.string.guide_first_week, Assessment.DAYS_NEEDED)))
        Text(bold(stringResource(R.string.guide_later)))
        Text(stringResource(R.string.guide_more))
        Text(stringResource(R.string.guide_repeat))
        Note(stringResource(R.string.guide_advice))
    }
    Block(stringResource(R.string.guide_result)) {
        Text(stringResource(R.string.guide_hz))
        Text(stringResource(R.string.guide_color))
        Text(stringResource(R.string.guide_low))
    }
    Block { Text(stringResource(R.string.guide_limit)) }
    Button(onDone, Modifier.fillMaxWidth()) { Text(stringResource(if (isFirstStart) R.string.guide_read else R.string.done), fontWeight = FontWeight.SemiBold) }
}

/** Overview of one test: the rough assessment, the value, and every single flicker. */
@Composable
fun ResultPage(result: TestResult, assessment: Assessment, onShare: () -> Unit, onDelete: () -> Unit, onBack: () -> Unit) = Page(day(result.date), {
    TextButton(onShare) { Text(stringResource(R.string.share)) }
    TextButton(onBack) { Text(stringResource(R.string.done)) }
}) {
    var asksDelete by remember { mutableStateOf(false) }
    val difference = assessment.difference
    val (title, text) = when {
        !result.isReliable -> stringResource(R.string.unreliable_title) to stringResource(R.string.unreliable_text)
        difference == null -> stringResource(R.string.none_title) to stringResource(R.string.none_text)
        else -> stringResource(if (difference < 0) R.string.below else R.string.above, number("%.1f", abs(difference))) to
            number("%.1f", result.threshold - difference).let {
                if (assessment.knownDays >= Assessment.DAYS_NEEDED) stringResource(R.string.usual, it)
                else stringResource(R.string.usual_first, it, assessment.knownDays, Assessment.DAYS_NEEDED)
            }
    }
    Block {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Dot(assessment.level)
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        Text(text)
        Note(stringResource(R.string.rough))
    }
    Block(stringResource(R.string.value)) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(number("%.1f Hz", result.threshold), fontSize = 44.sp, fontWeight = FontWeight.SemiBold)
            Text(number("± %.1f", result.uncertainty), Modifier.padding(bottom = 8.dp), quiet, fontSize = 20.sp)
        }
        Fact(stringResource(R.string.reaction), "${result.reaction} ms")
        Fact(stringResource(R.string.false_taps), "${result.falseTaps}")
        Fact(stringResource(R.string.missed), "${result.missedEasy}")
    }
    if (result.runs.isNotEmpty()) Block(stringResource(R.string.all_flickers, result.runs.size)) {
        Flickers(result)
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) { Text("● " + stringResource(R.string.seen), color = green); Text("✕ " + stringResource(R.string.not_seen), color = quiet) }
        Note(stringResource(R.string.line))
    }
    TextButton({ asksDelete = true }) { Text(stringResource(R.string.delete_this)) }
    if (asksDelete) AlertDialog({ asksDelete = false }, { TextButton(onDelete) { Text(stringResource(R.string.delete)) } },
        dismissButton = { TextButton({ asksDelete = false }) { Text(stringResource(R.string.cancel)) } }, text = { Text(stringResource(R.string.delete_ask, day(result.date))) })
}

/** What the test measures, how to do it, and what happens to the results (nothing leaves the phone). */
@Composable
fun AboutPage(store: ResultStore, mail: Mail, onBack: () -> Unit) = Page(stringResource(R.string.about_title), { TextButton(onBack) { Text(stringResource(R.string.done)) } }) {
    Block(stringResource(R.string.about_measures)) {
        Text(stringResource(R.string.about_cff))
        Text(stringResource(R.string.about_how, Estimator.RUNS_PER_TEST))
    }
    Block(stringResource(R.string.about_useful)) {
        Text(stringResource(R.string.about_same))
        Text(stringResource(R.string.about_compare))
        Text(stringResource(R.string.about_usual, Assessment.DAYS_NEEDED, Assessment.DAYS_KEPT))
        var asksRestart by remember { mutableStateOf(false) }
        if (store.results.isNotEmpty()) TextButton({ asksRestart = true }) { Text(stringResource(R.string.restart)) }
        store.restart?.let { Note(stringResource(R.string.restart_since, day(it))) }
        if (asksRestart) AlertDialog({ asksRestart = false }, { TextButton({ store.restartComparison(); asksRestart = false }) { Text(stringResource(R.string.restart_yes)) } },
            dismissButton = { TextButton({ asksRestart = false }) { Text(stringResource(R.string.cancel)) } },
            title = { Text(stringResource(R.string.restart_ask)) }, text = { Text(stringResource(R.string.restart_why)) })
    }
    Block(stringResource(R.string.colors)) {
        for ((level, meaning) in listOf(
            Assessment.Level.GREEN to stringResource(R.string.color_green), Assessment.Level.YELLOW to stringResource(R.string.color_yellow),
            Assessment.Level.ORANGE to stringResource(R.string.color_orange), Assessment.Level.RED to stringResource(R.string.color_red),
            Assessment.Level.NONE to stringResource(R.string.color_none),
        )) Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) { Dot(level); Text(meaning) }
        Note(stringResource(R.string.color_note))
    }
    Block(stringResource(R.string.warning)) {
        Text(stringResource(R.string.guide_warning))
        Text(stringResource(R.string.about_device))
    }
    Block(stringResource(R.string.privacy)) {
        Text(stringResource(R.string.privacy_none), fontWeight = FontWeight.Bold)
        Text(stringResource(R.string.privacy_net))
        Text(stringResource(R.string.privacy_file))
        Text(stringResource(R.string.privacy_delete))
    }
    Block { Fact(stringResource(R.string.version), mail.version); Fact(stringResource(R.string.developer), "Stephan Günther") }
}

/** Says what is in the mail and who gets it, before the mail opens. */
@Composable
fun SendPage(store: ResultStore, mail: Mail, onBack: () -> Unit) = Page(stringResource(R.string.send_title), { TextButton(onBack) { Text(stringResource(R.string.close)) } }) {
    var hasNoMail by remember { mutableStateOf(false) }
    Block(stringResource(R.string.optional)) { Text(stringResource(R.string.send_same)) }
    Block(stringResource(R.string.send_contains)) {
        Text(if (store.results.size == 1) stringResource(R.string.send_one) else stringResource(R.string.send_many, store.results.size))
        Fact(stringResource(R.string.app_id), mail.appID)
        Fact(stringResource(R.string.phone_app), "${mail.model}, ${mail.version}")
        Text(stringResource(R.string.send_address))
    }
    Block(stringResource(R.string.send_who)) {
        Text(stringResource(R.string.send_developer, Mail.ADDRESS))
    }
    Button({ hasNoMail = !mail.open(store) }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.send_agree)) }
    if (hasNoMail) Text(stringResource(R.string.no_mail), color = Assessment.Level.ORANGE.color)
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

/** Turns **words** into bold words. */
private fun bold(text: String) = buildAnnotatedString {
    text.split("**").forEachIndexed { i, part -> if (i % 2 == 1) withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(part) } else append(part) }
}

@Composable
private fun Note(text: String) = Text(text, color = quiet, style = MaterialTheme.typography.bodySmall)

@Composable
private fun Fact(name: String, value: String) = Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(16.dp)) {
    Text(name)
    Text(value, Modifier.weight(1f), quiet, textAlign = TextAlign.End)
}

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
