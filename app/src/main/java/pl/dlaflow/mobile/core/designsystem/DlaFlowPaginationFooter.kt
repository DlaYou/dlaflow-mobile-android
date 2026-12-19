package pl.dlaflow.mobile.core.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first

@Composable
internal fun DlaFlowPaginationFooter(
    colors: DlaFlowComposeColors,
    nextPage: Any?,
    isLoading: Boolean,
    label: String,
    onLoadMore: () -> Unit,
) {
    if (nextPage == null && !isLoading) return

    key(nextPage) {
        val fullyVisible = remember { mutableStateOf(false) }
        val currentLoadMore = rememberUpdatedState(onLoadMore)
        var visibilityModifier: Modifier = Modifier
        if (nextPage != null) {
            visibilityModifier = Modifier.onGloballyPositioned { coordinates ->
                val height = coordinates.size.height
                fullyVisible.value = height > 0 && coordinates.boundsInRoot().height.roundToInt() >= height
            }
            LaunchedEffect(Unit) {
                snapshotFlow { fullyVisible.value }.first { it }
                currentLoadMore.value()
            }
        }

        Box(
            modifier = visibilityModifier.fillMaxWidth().heightIn(min = 44.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (isLoading) DlaFlowLoadingIndicator(colors, label)
        }
    }
}
