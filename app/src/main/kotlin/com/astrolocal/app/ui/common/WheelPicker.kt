package com.astrolocal.app.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.astrolocal.app.ui.theme.AstroColors
import kotlin.math.abs

private val ITEM_HEIGHT = 44.dp
private const val VISIBLE_ITEMS = 5

/**
 * A snapping wheel column.
 *
 * Birth details are the one screen where the stock calendar grid is genuinely bad: reaching
 * 1994 means paging back three hundred months, and the year label is a small tap target. Three
 * spinning columns get to any date in a couple of flicks, which is also what every other
 * astrology app does — so it is the interaction users already expect here.
 */
@Composable
fun WheelPicker(
    items: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state = rememberLazyListState(initialFirstVisibleItemIndex = selectedIndex)
    val fling = rememberSnapFlingBehavior(lazyListState = state)

    // The item under the centre line is the selection. Deriving it from scroll position
    // rather than from taps is what makes the wheel feel continuous.
    val centeredIndex by remember {
        derivedStateOf {
            val offset = if (state.firstVisibleItemScrollOffset > 0) {
                state.firstVisibleItemScrollOffset.toFloat() /
                    (state.layoutInfo.visibleItemsInfo.firstOrNull()?.size ?: 1)
            } else {
                0f
            }
            (state.firstVisibleItemIndex + offset.toInt()).coerceIn(0, (items.size - 1).coerceAtLeast(0))
        }
    }

    LaunchedEffect(centeredIndex) {
        if (centeredIndex != selectedIndex) onSelected(centeredIndex)
    }

    LaunchedEffect(selectedIndex) {
        if (abs(selectedIndex - state.firstVisibleItemIndex) > 1) {
            state.scrollToItem(selectedIndex)
        }
    }

    Box(
        modifier.height(ITEM_HEIGHT * VISIBLE_ITEMS),
        contentAlignment = Alignment.Center,
    ) {
        // Selection band sits behind the list so the centred row reads as chosen.
        Box(
            Modifier
                .fillMaxWidth()
                .height(ITEM_HEIGHT)
                .clip(RoundedCornerShape(10.dp))
                .background(AstroColors.SurfaceGlass),
        )

        LazyColumn(
            state = state,
            flingBehavior = fling,
            horizontalAlignment = Alignment.CenterHorizontally,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                vertical = ITEM_HEIGHT * (VISIBLE_ITEMS / 2),
            ),
        ) {
            items(items.size) { index ->
                val distance = abs(index - centeredIndex)
                Box(
                    Modifier
                        .height(ITEM_HEIGHT)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        items[index],
                        // Fading with distance gives the column depth without a real 3D wheel.
                        modifier = Modifier.alpha(
                            when (distance) {
                                0 -> 1f
                                1 -> 0.55f
                                2 -> 0.28f
                                else -> 0.12f
                            },
                        ),
                        color = if (distance == 0) AstroColors.Gold else AstroColors.TextPrimary,
                        fontSize = if (distance == 0) 19.sp else 17.sp,
                        fontWeight = if (distance == 0) FontWeight.SemiBold else FontWeight.Normal,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

/** Three-column date wheel: day, month, year. */
@Composable
fun DateWheel(
    day: Int,
    month: Int,
    year: Int,
    onChange: (day: Int, month: Int, year: Int) -> Unit,
    minYear: Int = 1900,
    maxYear: Int = java.time.LocalDate.now().year,
    modifier: Modifier = Modifier,
) {
    val months = listOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec",
    )
    val years = (minYear..maxYear).toList()

    // Day count depends on month and year, so February shrinks correctly and leap years work.
    val daysInMonth = java.time.YearMonth.of(year, month).lengthOfMonth()
    val days = (1..daysInMonth).toList()

    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        WheelPicker(
            items = days.map { it.toString().padStart(2, '0') },
            selectedIndex = (day - 1).coerceIn(0, days.lastIndex),
            onSelected = { onChange(it + 1, month, year) },
            modifier = Modifier.weight(0.9f),
        )
        WheelPicker(
            items = months,
            selectedIndex = month - 1,
            onSelected = { newMonth ->
                // Clamp the day when moving to a shorter month, e.g. 31 Jan → 28 Feb.
                val maxDay = java.time.YearMonth.of(year, newMonth + 1).lengthOfMonth()
                onChange(day.coerceAtMost(maxDay), newMonth + 1, year)
            },
            modifier = Modifier.weight(1f),
        )
        WheelPicker(
            items = years.map { it.toString() },
            selectedIndex = (year - minYear).coerceIn(0, years.lastIndex),
            onSelected = { index ->
                val newYear = years[index]
                val maxDay = java.time.YearMonth.of(newYear, month).lengthOfMonth()
                onChange(day.coerceAtMost(maxDay), month, newYear)
            },
            modifier = Modifier.weight(1.1f),
        )
    }
}

/** Hour, minute and AM/PM columns. Birth times are usually remembered in 12-hour form. */
@Composable
fun TimeWheel(
    hour: Int,
    minute: Int,
    onChange: (hour: Int, minute: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isPm = hour >= 12
    val hour12 = when {
        hour % 12 == 0 -> 12
        else -> hour % 12
    }

    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        WheelPicker(
            items = (1..12).map { it.toString().padStart(2, '0') },
            selectedIndex = hour12 - 1,
            onSelected = { index ->
                val newHour12 = index + 1
                val h24 = when {
                    isPm && newHour12 == 12 -> 12
                    isPm -> newHour12 + 12
                    newHour12 == 12 -> 0
                    else -> newHour12
                }
                onChange(h24, minute)
            },
            modifier = Modifier.weight(1f),
        )
        WheelPicker(
            items = (0..59).map { it.toString().padStart(2, '0') },
            selectedIndex = minute,
            onSelected = { onChange(hour, it) },
            modifier = Modifier.weight(1f),
        )
        WheelPicker(
            items = listOf("AM", "PM"),
            selectedIndex = if (isPm) 1 else 0,
            onSelected = { index ->
                val pm = index == 1
                val h24 = when {
                    pm && hour12 == 12 -> 12
                    pm -> hour12 + 12
                    hour12 == 12 -> 0
                    else -> hour12
                }
                onChange(h24, minute)
            },
            modifier = Modifier.weight(0.8f),
        )
    }
}

/** Column headers so the wheels are self-explanatory. */
@Composable
fun WheelLabels(labels: List<Pair<String, Float>>, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.forEach { (text, weight) ->
            Text(
                text,
                Modifier.weight(weight),
                style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                color = AstroColors.Muted,
                textAlign = TextAlign.Center,
            )
        }
    }
    Spacer(Modifier.height(4.dp))
}
