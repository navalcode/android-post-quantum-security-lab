package dev.navalcode.pqlab

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import dev.navalcode.pqlab.core.Family

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { LabTheme { LabApp(viewModel()) } }
    }
}

private val light =
    lightColorScheme(
        primary = Color(0xFF006B55),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFCEF5E6),
        onPrimaryContainer = Color(0xFF093E33),
        secondary = Color(0xFF285B91),
        secondaryContainer = Color(0xFFDBEAFF),
        onSecondaryContainer = Color(0xFF16395B),
        tertiary = Color(0xFF664697),
        tertiaryContainer = Color(0xFFEBDEFF),
        onTertiaryContainer = Color(0xFF462B6A),
        background = Color(0xFFF1F6F5),
        onBackground = Color(0xFF10272B),
        surface = Color(0xFFF8FBFA),
        onSurface = Color(0xFF10272B),
        surfaceVariant = Color(0xFFDFEBE8),
        onSurfaceVariant = Color(0xFF3B5557),
        surfaceContainer = Color(0xFFE9F2EF),
        outline = Color(0xFF65807F),
    )

private val dark =
    darkColorScheme(
        primary = Color(0xFF79E8BE),
        onPrimary = Color(0xFF00382C),
        primaryContainer = Color(0xFF193E33),
        onPrimaryContainer = Color(0xFFB2F4DB),
        secondary = Color(0xFFA8CEFF),
        secondaryContainer = Color(0xFF223B56),
        onSecondaryContainer = Color(0xFFDAEAFF),
        tertiary = Color(0xFFDEC4FF),
        tertiaryContainer = Color(0xFF3A2D54),
        onTertiaryContainer = Color(0xFFEDDEFF),
        background = Color(0xFF0C161C),
        onBackground = Color(0xFFE6F4F2),
        surface = Color(0xFF122128),
        onSurface = Color(0xFFE6F4F2),
        surfaceVariant = Color(0xFF273C42),
        onSurfaceVariant = Color(0xFFB8CCCB),
        surfaceContainer = Color(0xFF17272F),
        outline = Color(0xFF789291),
    )

@Composable
private fun LabTheme(content: @Composable () -> Unit) {
    val type =
        Typography(
            headlineLarge =
                TextStyle(fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 38.sp),
            headlineMedium =
                TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 25.sp, lineHeight = 30.sp),
            titleLarge =
                TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 21.sp, lineHeight = 27.sp),
            titleMedium =
                TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
            bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 23.sp),
            bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
            labelMedium =
                TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 16.sp),
        )
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) dark else light,
        typography = type,
        content = content,
    )
}

private enum class Destination(@param:StringRes val label: Int) {
    OVERVIEW(R.string.nav_overview),
    EXPERIMENTS(R.string.nav_experiments),
    TLS(R.string.nav_tls),
    LEARN(R.string.nav_learn),
    DEVICE(R.string.device_title),
    EXCHANGE(R.string.exchange_title);

    val inNavigationBar: Boolean
        get() = this != DEVICE && this != EXCHANGE
}

@Composable
private fun LabApp(model: LabModel) {
    val state by model.state.collectAsStateWithLifecycle()
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route ?: Destination.OVERVIEW.name
    val notices = remember { SnackbarHostState() }
    val notice =
        state.fileState?.let {
            stringResource(
                when (it) {
                    FileState.SAVED -> R.string.saved
                    FileState.ERROR -> R.string.file_error
                    FileState.CHECKLIST_ERROR -> R.string.checklist_error
                },
            )
        }
    LaunchedEffect(notice) {
        if (notice != null) {
            notices.showSnackbar(notice)
            model.markFileState(null)
        }
    }

    fun select(destination: Destination) {
        nav.navigate(destination.name) {
            if (destination.inNavigationBar) {
                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                restoreState = true
            }
            launchSingleTop = true
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(notices) },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                Destination.entries
                    .filter { it.inNavigationBar }
                    .forEach { destination ->
                        NavigationBarItem(
                            selected =
                                destination.name == route ||
                                    (destination == Destination.OVERVIEW &&
                                        route in
                                            setOf(
                                                Destination.DEVICE.name,
                                                Destination.EXCHANGE.name,
                                            )),
                            onClick = { select(destination) },
                            icon = { NavigationMark(destination) },
                            label = { Text(stringResource(destination.label)) },
                            modifier = Modifier.testTag("tab_${destination.name.lowercase()}"),
                        )
                    }
            }
        },
    ) { padding ->
        NavHost(nav, Destination.OVERVIEW.name, Modifier.padding(padding)) {
            composable(Destination.OVERVIEW.name) {
                Overview(
                    state,
                    experiments = { select(Destination.EXPERIMENTS) },
                    tls = { select(Destination.TLS) },
                    device = { select(Destination.DEVICE) },
                    exchange = { select(Destination.EXCHANGE) },
                )
            }
            composable(Destination.EXPERIMENTS.name) { Experiments(state, model) }
            composable(Destination.TLS.name) { Connections(state, model) }
            composable(Destination.LEARN.name) { Education(model) }
            composable(Destination.EXCHANGE.name) {
                ExchangeScreen(viewModel()) { nav.popBackStack() }
            }
            composable(Destination.DEVICE.name) {
                DeviceScreen(state, model) { nav.popBackStack() }
            }
        }
    }
}

@Composable
private fun NavigationMark(destination: Destination) {
    val tone = MaterialTheme.colorScheme.onSurface
    Canvas(Modifier.size(21.dp)) {
        val w = size.width
        val stroke = 1.8.dp.toPx()
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
            drawLine(tone, Offset(w * x1, w * y1), Offset(w * x2, w * y2), stroke)
        when (destination) {
            Destination.OVERVIEW -> {
                listOf(.12f, .56f).forEach { x ->
                    listOf(.12f, .56f).forEach { y ->
                        drawRect(
                            tone,
                            Offset(w * x, w * y),
                            Size(w * .31f, w * .31f),
                            style = Stroke(stroke),
                        )
                    }
                }
            }
            Destination.EXPERIMENTS -> {
                line(.3f, .14f, .7f, .14f)
                line(.4f, .14f, .4f, .43f)
                line(.6f, .14f, .6f, .43f)
                line(.4f, .43f, .21f, .84f)
                line(.6f, .43f, .79f, .84f)
                line(.21f, .84f, .79f, .84f)
                line(.33f, .64f, .67f, .64f)
            }
            Destination.TLS -> {
                listOf(.24f, .76f).forEach { x ->
                    drawCircle(tone, w * .13f, Offset(w * x, w * x), style = Stroke(stroke))
                }
                line(.34f, .34f, .66f, .66f)
                line(.21f, .73f, .37f, .57f)
                line(.63f, .43f, .79f, .27f)
            }
            Destination.LEARN -> {
                drawRect(
                    tone,
                    Offset(w * .2f, w * .13f),
                    Size(w * .6f, w * .72f),
                    style = Stroke(stroke),
                )
                line(.35f, .36f, .65f, .36f)
                line(.35f, .55f, .65f, .55f)
            }
            Destination.DEVICE,
            Destination.EXCHANGE -> Unit
        }
    }
}

@Composable
internal fun LabPage(content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier =
                Modifier.widthIn(max = 720.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            content = content,
        )
    }
}

@Composable
internal fun Intro(@StringRes title: Int, @StringRes body: Int) {
    Text(
        stringResource(title),
        style = MaterialTheme.typography.headlineLarge,
        modifier = Modifier.semantics { heading() },
    )
    Text(stringResource(body), color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun Section(@StringRes label: Int) {
    Text(
        stringResource(label),
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.semantics { heading() },
    )
}

@Composable
internal fun Panel(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(padding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content,
        )
    }
}

@Composable
internal fun DataRow(label: String, value: String) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun Overview(
    state: LabState,
    experiments: () -> Unit,
    tls: () -> Unit,
    device: () -> Unit,
    exchange: () -> Unit,
) = LabPage {
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painterResource(R.drawable.pqlab_mark),
            null,
            Modifier.size(34.dp).clip(RoundedCornerShape(8.dp)),
        )
        Column {
            Text("PQLab", style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.brand_descriptor),
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
    Box(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.horizontalGradient(listOf(Color(0xFF122932), Color(0xFF163B3B))),
                RoundedCornerShape(22.dp),
            ),
    ) {
        Canvas(Modifier.matchParentSize()) {
            val center = Offset(size.width * .92f, size.height * .64f)
            val radius = size.height * .58f
            repeat(5) { index ->
                val r = radius * (.26f + index * .16f)
                val path =
                    Path().apply {
                        moveTo(center.x - r, center.y)
                        lineTo(center.x, center.y - r * .78f)
                        lineTo(center.x + r, center.y)
                        lineTo(center.x, center.y + r * .78f)
                        close()
                    }
                drawPath(
                    path,
                    Color(0xFF8BF2C6).copy(alpha = .37f - index * .04f),
                    style = Stroke(1.3.dp.toPx()),
                )
            }
            drawCircle(Color(0xFF99F0CF), 3.dp.toPx(), center)
        }
        Column(Modifier.widthIn(max = 530.dp).padding(horizontal = 20.dp, vertical = 23.dp)) {
            Text(
                stringResource(R.string.hero_caption),
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFF92EBCB),
            )
            Spacer(Modifier.height(9.dp))
            Text(
                stringResource(R.string.hero_title),
                style = MaterialTheme.typography.headlineLarge,
                color = Color(0xFFF3FBF8),
                modifier = Modifier.semantics { heading() },
            )
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.hero_body),
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFFCBDEDC),
                modifier = Modifier.widthIn(max = 262.dp),
            )
        }
    }
    val deviceSnapshot = state.device
    Panel {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Metric(
                deviceSnapshot?.capabilities?.count { it.value.available }?.toString() ?: "—",
                stringResource(R.string.available),
                Modifier.weight(1f),
            )
            Metric(
                state.reports.size.toString(),
                stringResource(R.string.completed),
                Modifier.weight(1f),
            )
            Metric(
                state.reports.count { it.value.samples > 1 }.toString(),
                stringResource(R.string.benchmarks),
                Modifier.weight(1f),
            )
        }
    }
    Section(R.string.open_module)
    ModuleCard(R.string.pq_module, R.string.pq_module_body, Family.POST_QUANTUM, experiments)
    ModuleCard(R.string.tls_module, R.string.tls_module_body, null, tls)
    ModuleCard(R.string.exchange_title, R.string.exchange_module, Family.POST_QUANTUM, exchange)
    ModuleCard(R.string.device_title, R.string.device_intro, Family.CLASSICAL, device)
    val latest = state.reports.values.lastOrNull()
    if (latest != null) {
        Panel {
            Text(stringResource(R.string.latest_run), style = MaterialTheme.typography.labelMedium)
            Text(latest.algorithm.label, style = MaterialTheme.typography.titleMedium)
            DataRow(stringResource(R.string.provider), latest.provider)
        }
    }
}

@Composable
private fun Metric(value: String, label: String, modifier: Modifier) {
    Column(modifier) {
        Text(
            value,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun ModuleCard(
    @StringRes title: Int,
    @StringRes body: Int,
    family: Family?,
    open: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val color =
        when (family) {
            Family.CLASSICAL -> scheme.secondaryContainer
            Family.POST_QUANTUM -> scheme.primaryContainer
            null -> scheme.tertiaryContainer
        }
    val content =
        when (family) {
            Family.CLASSICAL -> scheme.onSecondaryContainer
            Family.POST_QUANTUM -> scheme.onPrimaryContainer
            null -> scheme.onTertiaryContainer
        }
    Surface(
        onClick = open,
        shape = RoundedCornerShape(17.dp),
        color = color,
        contentColor = content,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(15.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(body), style = MaterialTheme.typography.bodyMedium)
            }
            Text("→", style = MaterialTheme.typography.titleLarge)
        }
    }
}
