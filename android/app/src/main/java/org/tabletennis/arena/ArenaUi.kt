package org.tabletennis.arena

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val ArenaColors = lightColorScheme(
    primary = Color(0xFF2359CF), onPrimary = Color.White,
    primaryContainer = Color(0xFFD9E7FF), onPrimaryContainer = Color(0xFF0E3D92),
    secondary = Color(0xFF315E9D), onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCEAFF), onSecondaryContainer = Color(0xFF173D70),
    background = Color(0xFFF5F8FC), onBackground = Color(0xFF172B49),
    surface = Color.White, onSurface = Color(0xFF172B49),
    surfaceVariant = Color(0xFFE8F0FE), onSurfaceVariant = Color(0xFF466080),
    surfaceContainer = Color(0xFFEAF2FF), surfaceContainerHigh = Color(0xFFE0EBFE),
    outline = Color(0xFF637A9C), outlineVariant = Color(0xFFD2E0F5),
    error = Color(0xFFA92D28), onError = Color.White
)

internal val HeroBlue = Color(0xFF2662D8)
internal val HeroAction = Color(0xFFE9F890)
internal val HeroActionText = Color(0xFF1B3562)
internal val ScoreA = Color(0xFF245AD1)
internal val ScoreB = Color(0xFFAF3C47)
internal val ScoreASecondary = Color(0xFFEDF4FF)
internal val ScoreBSecondary = Color(0xFFFFE8E4)

internal data class BoardColors(val background: Color, val text: Color, val muted: Color, val accent: Color)

internal val ArenaBoard = BoardColors(Color(0xFFEDF4FF), Color(0xFF173158), Color(0xFF436187), Color(0xFF184DAF))

internal data class ArenaStatusColors(
    val positive: Color,
    val caution: Color,
    val cautionContainer: Color,
    val sideA: Color,
    val sideB: Color
)

internal val ArenaStatus = ArenaStatusColors(
    Color(0xFF22674F), Color(0xFF795016), Color(0xFFFFECCC), Color(0xFF2054AE), Color(0xFFA23C43)
)

private val ArenaTypography = Typography(
    headlineLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Black, fontSize = 32.sp, lineHeight = 40.sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 25.sp, lineHeight = 33.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 23.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 17.sp)
)

@Composable
internal fun ArenaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ArenaColors,
        typography = ArenaTypography,
        shapes = Shapes(
            small = RoundedCornerShape(10.dp),
            medium = RoundedCornerShape(14.dp),
            large = RoundedCornerShape(20.dp),
            extraLarge = RoundedCornerShape(24.dp)
        ),
        content = content
    )
}

@Composable
internal fun ArenaTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    emblem: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(start = if (onBack != null) 8.dp else 20.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "返回") }
        if (emblem) {
            Image(painterResource(R.drawable.ic_app), null, Modifier.size(34.dp))
            Spacer(Modifier.width(10.dp))
        }
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
        actions()
    }
}

@Composable
internal fun ArenaPanel(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surface,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = color) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable
internal fun StatusBadge(label: String, foreground: Color, container: Color) {
    Surface(color = container, contentColor = foreground, shape = CircleShape) {
        Text(label, Modifier.padding(horizontal = 10.dp, vertical = 5.dp), style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
internal fun ArenaNumber(
    number: Int,
    size: TextUnit,
    color: Color,
    modifier: Modifier = Modifier,
    align: TextAlign = TextAlign.Start
) {
    Text(
        text = number.toString(), modifier = modifier,
        style = TextStyle(
            fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Black,
            fontFeatureSettings = "tnum", fontSize = size, lineHeight = size,
            letterSpacing = (-1).sp, color = color, textAlign = align
        ),
        maxLines = 1, softWrap = false
    )
}

@Composable
internal fun CourtArtwork(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        fun at(x: Float, y: Float) = Offset(size.width * x, size.height * y)

        val backLeft = at(.35f, .14f)
        val backRight = at(.90f, .32f)
        val frontRight = at(.73f, .87f)
        val frontLeft = at(.07f, .62f)
        val leftNet = androidx.compose.ui.geometry.lerp(backLeft, frontLeft, .50f)
        val rightNet = androidx.compose.ui.geometry.lerp(backRight, frontRight, .50f)
        val outline = Path().apply {
            moveTo(backLeft.x, backLeft.y)
            lineTo(backRight.x, backRight.y)
            lineTo(frontRight.x, frontRight.y)
            lineTo(frontLeft.x, frontLeft.y)
            close()
        }
        val courtLine = Color(0xFFDBEBFF)
        drawPath(outline, Color(0xFF4E85EE))
        drawPath(outline, courtLine.copy(alpha = .85f), style = Stroke(1.5.dp.toPx()))
        drawLine(courtLine.copy(alpha = .65f), androidx.compose.ui.geometry.lerp(backLeft, backRight, .5f), androidx.compose.ui.geometry.lerp(frontLeft, frontRight, .5f), 1.dp.toPx())
        drawLine(Color.White, leftNet, rightNet, 2.dp.toPx(), cap = StrokeCap.Round)
        drawLine(courtLine, leftNet, leftNet - at(0f, .10f), 1.dp.toPx())
        drawLine(courtLine, rightNet, rightNet - at(0f, .10f), 1.dp.toPx())
        drawLine(courtLine, leftNet - at(0f, .10f), rightNet - at(0f, .10f), 1.dp.toPx())
        drawCircle(HeroAction.copy(alpha = .2f), size.minDimension * .075f, at(.51f, .11f))
        drawCircle(HeroAction, size.minDimension * .033f, at(.51f, .11f))
    }
}

@Composable
internal fun ArenaActionIcon(icon: ImageVector, label: String, onClick: () -> Unit, enabled: Boolean = true) {
    IconButton(onClick = onClick, enabled = enabled) { Icon(icon, label) }
}

@Composable
internal fun SideMark(side: String, color: Color, modifier: Modifier = Modifier) {
    Box(modifier.size(32.dp).background(color.copy(alpha = .12f), RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
        Text(side, color = color, style = MaterialTheme.typography.labelLarge)
    }
}
