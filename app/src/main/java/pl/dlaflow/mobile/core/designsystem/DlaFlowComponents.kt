package pl.dlaflow.mobile.core.designsystem

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import androidx.compose.ui.unit.TextUnit
import java.util.Locale

@Composable
internal fun DlaFlowScreenHeader(
    colors: DlaFlowComposeColors,
    title: String,
    subtitle: String = "",
    subtitleColor: Color = colors.textMuted,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = title,
            color = colors.textStrong,
            fontSize = 18.sp,
            fontFamily = DlaFlowInter,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.sp,
            lineHeight = 24.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics { heading() },
        )
        if (subtitle.isNotBlank()) {
            Spacer(Modifier.height(DlaFlowDimensions.headerGap))
            Text(
                text = subtitle,
                color = subtitleColor,
                fontSize = 10.5.sp,
                fontFamily = DlaFlowInter,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.sp,
                lineHeight = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun DlaFlowBackHeader(
    colors: DlaFlowComposeColors,
    title: String,
    subtitle: String,
    backContentDescription: String,
    modifier: Modifier = Modifier,
    backButtonModifier: Modifier = Modifier,
    backButtonVisualSize: Dp = DlaFlowDimensions.minimumTouchTarget,
    subtitleColor: Color = colors.textMuted,
    onBack: () -> Unit,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = backButtonModifier
                .size(DlaFlowDimensions.minimumTouchTarget)
                .clickable(role = Role.Button, onClick = onBack)
                .clearAndSetSemantics { contentDescription = backContentDescription },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(backButtonVisualSize)
                    .clip(RoundedCornerShape(DlaFlowDimensions.controlRadius))
                    .background(colors.surfaceSubtle)
                    .border(
                        DlaFlowDimensions.borderWidth,
                        colors.border,
                        RoundedCornerShape(DlaFlowDimensions.controlRadius),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = null,
                    tint = colors.text,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Spacer(Modifier.width(DlaFlowDimensions.inlineGap))
        Column(modifier = Modifier.weight(1f)) {
            DlaFlowScreenHeader(colors, title, subtitle, subtitleColor)
        }
    }
}

@Composable
internal fun DlaFlowHeaderIconButton(
    colors: DlaFlowComposeColors,
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean = true,
    outlined: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = if (outlined) RoundedCornerShape(DlaFlowDimensions.controlRadius) else CircleShape
    Box(
        modifier = modifier
            .size(DlaFlowDimensions.minimumTouchTarget)
            .clip(shape)
            .then(if (outlined) Modifier.background(colors.surface).border(1.dp, colors.border, shape) else Modifier)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = colors.text,
            modifier = Modifier.size(25.dp),
        )
    }
}

@Composable
internal fun DlaFlowCard(
    colors: DlaFlowComposeColors,
    accent: Boolean = false,
    radius: Dp = DlaFlowDimensions.controlRadius,
    bottomPadding: Dp = DlaFlowDimensions.cardPadding,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(radius)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(DlaFlowDimensions.borderWidth, if (accent) colors.primarySoftBorder else colors.border, shape)
            .padding(
                start = DlaFlowDimensions.cardPadding,
                top = DlaFlowDimensions.cardPadding,
                end = DlaFlowDimensions.cardPadding,
                bottom = bottomPadding,
            ),
        content = content,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DlaFlowTextField(
    colors: DlaFlowComposeColors,
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isError: Boolean = false,
    placeholder: String? = null,
    supportingText: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        isError = isError,
        label = { Text(label) },
        placeholder = placeholder?.let { text -> { Text(text) } },
        supportingText = supportingText?.let { text -> { Text(text) } },
        singleLine = true,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        shape = RoundedCornerShape(DlaFlowDimensions.controlRadius),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = colors.primary,
            unfocusedBorderColor = colors.border,
            errorBorderColor = colors.danger,
            focusedLabelColor = colors.primary,
            cursorColor = colors.primary,
            focusedTextColor = colors.textStrong,
            unfocusedTextColor = colors.textStrong,
            focusedContainerColor = colors.surfaceSubtle,
            unfocusedContainerColor = colors.surfaceSubtle,
        ),
        modifier = modifier.fillMaxWidth(),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DlaFlowSearchField(
    colors: DlaFlowComposeColors,
    value: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = 1,
    placeholderFontSize: TextUnit = 12.sp,
    onValueChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        leadingIcon = {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = colors.textMuted,
                modifier = Modifier.size(19.dp),
            )
        },
        placeholder = {
            Text(placeholder, color = colors.textMuted, fontSize = placeholderFontSize, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        shape = RoundedCornerShape(DlaFlowDimensions.controlRadius),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = colors.primary,
            unfocusedBorderColor = colors.border,
            focusedLabelColor = colors.primary,
            cursorColor = colors.primary,
            focusedTextColor = colors.textStrong,
            unfocusedTextColor = colors.textStrong,
            focusedContainerColor = colors.surfaceSubtle,
            unfocusedContainerColor = colors.surfaceSubtle,
        ),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
internal fun DlaFlowFilterChip(
    colors: DlaFlowComposeColors,
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    onClick: () -> Unit,
    count: Int? = null,
    tabStyle: Boolean = false,
) {
    val shape = RoundedCornerShape(if (tabStyle) DlaFlowDimensions.controlRadius else DlaFlowDimensions.pillRadius)
    val selectedBackground = if (tabStyle) colors.textStrong else colors.primarySoft
    val labelColor = when {
        selected && tabStyle -> colors.surface
        selected -> colors.primary
        else -> colors.textMuted
    }
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = if (compact) 36.dp else DlaFlowDimensions.minimumTouchTarget)
            .heightIn(min = if (compact) 36.dp else DlaFlowDimensions.minimumTouchTarget)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (compact) 34.dp else 38.dp)
                .clip(shape)
                .background(if (selected) selectedBackground else colors.surface)
                .border(
                    DlaFlowDimensions.borderWidth,
                    if (selected && tabStyle) selectedBackground else if (selected) colors.primarySoftBorder else colors.border,
                    shape,
                )
                .padding(horizontal = if (compact) 9.dp else 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = label,
                    color = labelColor,
                    fontSize = if (compact) 10.sp else 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                count?.let {
                    Text(
                        text = it.coerceAtLeast(0).toString(),
                        color = labelColor,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(DlaFlowDimensions.pillRadius))
                            .background(if (tabStyle) Color.Transparent else if (selected) colors.primarySoft else colors.surfaceSubtle)
                            .padding(horizontal = if (tabStyle) 0.dp else 6.dp, vertical = 2.dp),
                    )
                }
            }
        }
    }
}

@Composable
internal fun DlaFlowSkeletonBlock(
    colors: DlaFlowComposeColors,
    modifier: Modifier,
    radius: Dp = DlaFlowDimensions.controlRadius,
) {
    val transition = rememberInfiniteTransition(label = "dlaflow-skeleton")
    val shimmerProgress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "dlaflow-skeleton-shimmer",
    )
    val shape = RoundedCornerShape(radius)
    Box(
        modifier = modifier
            .clip(shape)
            .background(colors.skeleton)
            .border(
                DlaFlowDimensions.borderWidth,
                colors.borderSubtle.copy(alpha = 0.55f),
                shape,
            ),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val sweepStart = -size.width + (size.width * 2f * shimmerProgress)
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color.Transparent, colors.skeletonShimmer, Color.Transparent),
                    start = Offset(sweepStart, 0f),
                    end = Offset(sweepStart + size.width, size.height),
                ),
            )
        }
    }
}

@Composable
internal fun DlaFlowLoadingIndicator(
    colors: DlaFlowComposeColors,
    label: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.widthIn(max = 320.dp),
        color = colors.surface,
        shape = RoundedCornerShape(DlaFlowDimensions.panelRadius),
        border = BorderStroke(DlaFlowDimensions.borderWidth, colors.borderSubtle),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(DlaFlowDimensions.inlineGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.size(24.dp).clip(CircleShape).background(colors.primarySoft),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp).clearAndSetSemantics {},
                    color = colors.primary,
                    strokeWidth = 2.dp,
                )
            }
            Text(
                text = label,
                modifier = Modifier.weight(1f, fill = false),
                color = colors.textStrong,
                fontFamily = DlaFlowInter,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
internal fun DlaFlowStateCard(
    colors: DlaFlowComposeColors,
    icon: ImageVector,
    iconColor: Color,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier) {
        DlaFlowCard(colors) {
            Row(verticalAlignment = Alignment.Top) {
                DlaFlowIcon(icon, iconColor, modifier = Modifier.size(40.dp))
                Spacer(Modifier.width(11.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        title,
                        color = colors.textStrong,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        lineHeight = 18.sp,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        description,
                        color = colors.textMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 17.sp,
                    )
                }
            }
        }
    }
}

@Composable
internal fun DlaFlowMetricBox(
    colors: DlaFlowComposeColors,
    label: String,
    value: String,
    valueColor: Color = colors.textStrong,
    note: String? = null,
    editable: Boolean = false,
    editLabel: String = "",
    modifier: Modifier = Modifier,
    onEdit: () -> Unit = {},
) {
    val boxModifier = if (editable) {
        modifier
            .heightIn(min = DlaFlowDimensions.minimumTouchTarget)
            .clickable(role = Role.Button, onClick = onEdit)
    } else {
        modifier
    }
    Column(
        modifier = boxModifier
            .clip(RoundedCornerShape(DlaFlowDimensions.controlRadius))
            .background(colors.surfaceSubtle)
            .border(DlaFlowDimensions.borderWidth, colors.borderSubtle, RoundedCornerShape(DlaFlowDimensions.controlRadius))
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = colors.textMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            if (editable && editLabel.isNotBlank()) {
                Text(editLabel, color = colors.primary, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            value,
            color = valueColor,
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (note != null) {
            Spacer(Modifier.height(1.dp))
            Text(note, color = colors.textMuted, fontSize = 10.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        }
    }
}

internal fun interface DlaFlowThumbnailLoader {
    suspend fun load(url: String, targetMaxDimension: Int): ImageBitmap?
}

@Composable
internal fun DlaFlowAvatar(
    colors: DlaFlowComposeColors,
    url: String,
    loader: DlaFlowThumbnailLoader,
    initial: String,
) {
    var bitmap by remember(loader, url) { mutableStateOf<ImageBitmap?>(null) }
    var targetSize by remember { mutableStateOf(0) }
    LaunchedEffect(loader, url, targetSize) {
        if (url.isNotBlank() && targetSize > 0) {
            bitmap = loader.load(url, targetSize)
        }
    }
    Box(
        modifier = Modifier
            .size(44.dp)
            .onSizeChanged { targetSize = maxOf(it.width, it.height) }
            .clip(CircleShape)
            .background(colors.primarySoft),
        contentAlignment = Alignment.Center,
    ) {
        val image = bitmap
        if (image != null) {
            Image(image, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Text(
                initial,
                color = if (colors.dark) colors.primary else colors.primaryDeep,
                fontSize = 19.sp,
                fontWeight = FontWeight.ExtraBold,
            )
        }
    }
}

@Composable
internal fun DlaFlowThumbnail(
    colors: DlaFlowComposeColors,
    url: String,
    loader: DlaFlowThumbnailLoader,
    modifier: Modifier = Modifier.size(38.dp),
    placeholderIcon: ImageVector = Icons.Rounded.Inventory2,
    contentDescription: String? = null,
    contentScale: ContentScale = ContentScale.Crop,
) {
    var bitmap by remember(loader, url) { mutableStateOf<ImageBitmap?>(null) }
    var targetMaxDimension by remember(loader, url) { mutableStateOf(0) }
    var imageLoadFailed by remember(loader, url, targetMaxDimension) { mutableStateOf(false) }
    val imageAlpha by animateFloatAsState(
        targetValue = if (bitmap != null) 1f else 0f,
        animationSpec = tween(durationMillis = 300),
        label = "thumbnail-fade-in",
    )
    LaunchedEffect(loader, url, targetMaxDimension) {
        if (url.isNotBlank() && targetMaxDimension > 0) {
            var loaded: ImageBitmap? = null
            repeat(3) { attempt ->
                if (loaded == null) {
                    loaded = runCatching { loader.load(url, targetMaxDimension) }
                        .onFailure { if (it is CancellationException) throw it }
                        .getOrNull()
                    if (loaded == null && attempt < 2) delay(160L)
                }
            }
            bitmap = loaded
            imageLoadFailed = loaded == null
        }
    }
    Box(
        modifier = modifier
            .onSizeChanged { size -> targetMaxDimension = maxOf(size.width, size.height) }
            .clip(RoundedCornerShape(DlaFlowDimensions.controlRadius))
            .background(colors.primarySoft)
            .border(DlaFlowDimensions.borderWidth, colors.primarySoftBorder, RoundedCornerShape(DlaFlowDimensions.controlRadius)),
        contentAlignment = Alignment.Center,
    ) {
        bitmap?.let { image ->
            Image(
                bitmap = image,
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize().alpha(imageAlpha),
            )
        } ?: if (url.isBlank() || imageLoadFailed) {
            Icon(
                imageVector = placeholderIcon,
                contentDescription = contentDescription,
                tint = colors.primary,
                modifier = Modifier.size(21.dp),
            )
        } else {
            DlaFlowSkeletonBlock(colors, Modifier.fillMaxSize(), DlaFlowDimensions.controlRadius)
        }
    }
}

@Composable
internal fun DlaFlowPrimaryButton(
    colors: DlaFlowComposeColors,
    icon: ImageVector,
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(DlaFlowDimensions.controlRadius),
        colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = Color.White),
        modifier = modifier.height(DlaFlowDimensions.minimumTouchTarget),
    ) {
        DlaFlowIcon(icon, Color.White, modifier = Modifier.size(DlaFlowDimensions.smallIcon))
        Spacer(Modifier.width(DlaFlowDimensions.inlineGap))
        Text(text, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun DlaFlowSecondaryButton(
    colors: DlaFlowComposeColors,
    icon: ImageVector,
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(DlaFlowDimensions.controlRadius),
        colors = ButtonDefaults.buttonColors(containerColor = colors.primarySoft, contentColor = colors.primary),
        modifier = modifier.height(DlaFlowDimensions.minimumTouchTarget),
    ) {
        DlaFlowIcon(icon, colors.primary, modifier = Modifier.size(DlaFlowDimensions.smallIcon))
        Spacer(Modifier.width(DlaFlowDimensions.inlineGap))
        Text(text, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun DlaFlowDangerButton(
    colors: DlaFlowComposeColors,
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(DlaFlowDimensions.controlRadius),
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.danger.copy(alpha = if (colors.dark) 0.14f else 0.06f),
            contentColor = colors.danger,
            disabledContainerColor = colors.surfaceSubtle,
            disabledContentColor = colors.textMuted,
        ),
        border = androidx.compose.foundation.BorderStroke(
            DlaFlowDimensions.borderWidth,
            colors.danger.copy(alpha = 0.24f),
        ),
        modifier = modifier.height(DlaFlowDimensions.minimumTouchTarget),
    ) {
        Text(text, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun DlaFlowNavigationRow(
    colors: DlaFlowComposeColors,
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = DlaFlowDimensions.minimumTouchTarget)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DlaFlowIcon(icon, colors.primary, modifier = Modifier.size(32.dp))
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.textStrong,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                color = colors.textMuted,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.textMuted.copy(alpha = 0.62f),
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
internal fun DlaFlowConfirmationDialog(
    colors: DlaFlowComposeColors,
    title: String,
    description: String,
    confirmLabel: String,
    dismissLabel: String,
    destructive: Boolean = false,
    confirmEnabled: Boolean = true,
    modifier: Modifier = Modifier,
    confirmButtonModifier: Modifier = Modifier,
    dismissButtonModifier: Modifier = Modifier,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        modifier = modifier,
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        titleContentColor = colors.textStrong,
        textContentColor = colors.text,
        title = { Text(title, fontWeight = FontWeight.ExtraBold) },
        text = { Text(description, fontWeight = FontWeight.Medium, lineHeight = 19.sp) },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                enabled = confirmEnabled,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = if (destructive) colors.danger else colors.primary,
                    disabledContentColor = colors.textMuted,
                ),
                modifier = confirmButtonModifier.defaultMinSize(minHeight = DlaFlowDimensions.minimumTouchTarget),
            ) {
                Text(confirmLabel, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = dismissButtonModifier.defaultMinSize(minHeight = DlaFlowDimensions.minimumTouchTarget),
            ) {
                Text(dismissLabel, color = colors.textMuted, fontWeight = FontWeight.Bold)
            }
        },
    )
}

@Composable
internal fun DlaFlowIcon(
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(DlaFlowDimensions.controlRadius))
            .background(color.copy(alpha = 0.13f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = color,
            modifier = Modifier.size(DlaFlowDimensions.smallIcon),
        )
    }
}

@Composable
internal fun DlaFlowStatusBadge(colors: DlaFlowComposeColors, text: String, compact: Boolean = false) {
    val shape = RoundedCornerShape(DlaFlowDimensions.pillRadius)
    Text(
        text = text,
        color = colors.primary,
        fontSize = if (compact) 9.sp else 11.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .clip(shape)
            .background(colors.primarySoft)
            .border(DlaFlowDimensions.borderWidth, colors.primarySoftBorder, shape)
            .padding(
                horizontal = DlaFlowDimensions.badgeHorizontalPadding,
                vertical = if (compact) 3.dp else DlaFlowDimensions.badgeVerticalPadding,
            ),
    )
}

@Composable
internal fun DlaFlowStatusStrip(colors: DlaFlowComposeColors, message: String) {
    if (message.isBlank()) return

    val shape = RoundedCornerShape(DlaFlowDimensions.controlRadius)
    Text(
        text = message,
        color = colors.textMuted,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 17.sp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surfaceSubtle)
            .border(DlaFlowDimensions.borderWidth, colors.border, shape)
            .padding(DlaFlowDimensions.statusPadding),
    )
}

@Composable
internal fun DlaFlowKeyValue(
    colors: DlaFlowComposeColors,
    label: String,
    value: String,
    adaptive: Boolean = false,
    modifier: Modifier = Modifier,
    labelModifier: Modifier = Modifier,
    valueModifier: Modifier = Modifier,
) {
    val stacked = adaptive && (
        LocalConfiguration.current.screenWidthDp <= 412 || LocalDensity.current.fontScale >= 1.2f
        )
    val semanticsModifier = modifier.clearAndSetSemantics {
        contentDescription = "$label: $value"
    }
    if (stacked) {
        Column(
            modifier = semanticsModifier
                .fillMaxWidth()
                .padding(vertical = DlaFlowDimensions.rowVerticalPadding),
        ) {
            Text(
                label,
                color = colors.textMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = labelModifier,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                color = colors.textStrong,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = valueModifier,
            )
        }
    } else {
        Row(
            modifier = semanticsModifier
                .fillMaxWidth()
                .padding(vertical = DlaFlowDimensions.rowVerticalPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                color = colors.textMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = labelModifier.weight(1f),
                maxLines = 2,
            )
            Text(
                text = value,
                color = colors.textStrong,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = valueModifier,
            )
        }
    }
}

@Composable
internal fun DlaFlowKpiTile(
    colors: DlaFlowComposeColors,
    label: String,
    value: String,
    icon: ImageVector,
    iconColor: Color,
    modifier: Modifier = Modifier,
    height: Dp = 98.dp,
    onClick: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(8.dp))
            .background(colors.surface)
            .border(1.dp, colors.border.copy(alpha = 0.78f), RoundedCornerShape(8.dp))
            .then(
                if (onClick != null) {
                    Modifier
                        .clickable(role = Role.Button, onClick = onClick)
                        .heightIn(min = DlaFlowDimensions.minimumTouchTarget)
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 9.dp, vertical = 9.dp),
    ) {
        DlaFlowIcon(icon, iconColor, modifier = Modifier.size(25.dp))
        Spacer(Modifier.height(6.dp))
        Text(value, color = colors.textStrong, fontSize = 18.5.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 20.sp)
        Spacer(Modifier.height(2.dp))
        Text(label, color = colors.textMuted, fontSize = 8.4.sp, fontWeight = FontWeight.SemiBold, lineHeight = 9.2.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun DlaFlowNotificationPreviewCard(
    colors: DlaFlowComposeColors,
    heading: String,
    openAllLabel: String,
    emptyTitle: String,
    emptySubtitle: String,
    isEmpty: Boolean,
    onOpenNotifications: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(colors.surface)
            .border(1.dp, colors.border, RoundedCornerShape(8.dp))
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(heading, color = colors.textStrong, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Button) { onOpenNotifications() }
                    .heightIn(min = DlaFlowDimensions.minimumTouchTarget)
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(openAllLabel, color = colors.primary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        if (isEmpty) {
            DlaFlowNotificationEmptyRow(colors, emptyTitle, emptySubtitle)
        } else {
            content()
        }
    }
}

@Composable
internal fun DlaFlowPhotoTaskCard(
    colors: DlaFlowComposeColors,
    title: String,
    productName: String,
    skuText: String,
    photosLabel: String,
    photosProgress: String,
    mediaCount: Int,
    maxPhotos: Int,
    takePhotoLabel: String,
    pickPhotoLabel: String,
    completeTaskLabel: String,
    highlighted: Boolean,
    onTakePhoto: () -> Unit,
    onPickPhoto: () -> Unit,
    onCompletePhotoTask: () -> Unit,
) {
    DlaFlowCard(colors, accent = highlighted) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.primarySoft),
                contentAlignment = Alignment.Center,
            ) {
                DlaFlowIcon(Icons.Rounded.PhotoCamera, colors.primary, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = colors.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(
                    productName,
                    color = colors.textStrong,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = 21.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (skuText.isNotBlank()) {
                    Text(skuText, color = colors.textMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        DlaFlowPhotoProgress(colors, photosLabel, photosProgress, mediaCount, maxPhotos)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            DlaFlowPrimaryButton(
                colors,
                Icons.Rounded.PhotoCamera,
                takePhotoLabel,
                modifier = Modifier.weight(1f),
                onClick = onTakePhoto,
            )
            DlaFlowSecondaryButton(
                colors,
                Icons.Rounded.PhotoLibrary,
                pickPhotoLabel,
                modifier = Modifier.weight(1f),
                onClick = onPickPhoto,
            )
        }
        Spacer(Modifier.height(10.dp))
        DlaFlowSecondaryButton(
            colors,
            Icons.Rounded.CheckCircle,
            completeTaskLabel,
            onClick = onCompletePhotoTask,
        )
    }
}

@Composable
private fun DlaFlowPhotoProgress(
    colors: DlaFlowComposeColors,
    label: String,
    progressText: String,
    current: Int,
    max: Int,
) {
    val safeMax = max.coerceAtLeast(1)
    val ratio = current.coerceIn(0, safeMax).toFloat() / safeMax.toFloat()
    Column {
        Row {
            Text(label, color = colors.textMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(progressText, color = colors.textMuted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(colors.borderSubtle),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(ratio)
                    .height(7.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(colors.primary),
            )
        }
    }
}

@Composable
internal fun DlaFlowNotificationRow(
    colors: DlaFlowComposeColors,
    title: String,
    description: String,
    tone: String,
    occurredLabel: String,
    onClick: (() -> Unit)? = null,
    expanded: Boolean = false,
) {
    val color = notificationPresentationToneColor(colors, tone)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (expanded) Modifier.heightIn(min = DlaFlowDimensions.minimumTouchTarget) else Modifier.height(60.dp))
            .then(
                if (onClick != null) {
                    Modifier.clickable(role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .padding(top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.Top,
    ) {
        DlaFlowNotificationToneIcon(notificationPresentationIcon(title, description), color)
        Spacer(Modifier.width(11.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(top = 1.dp),
        ) {
            Text(
                title,
                color = colors.textStrong,
                fontSize = if (expanded) 12.sp else 10.4.sp,
                fontWeight = if (expanded) FontWeight.Bold else FontWeight.ExtraBold,
                lineHeight = if (expanded) 16.sp else 12.sp,
                maxLines = if (expanded) Int.MAX_VALUE else 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(1.dp))
            Text(
                description,
                color = colors.textMuted,
                fontSize = if (expanded) 11.sp else 8.3.sp,
                fontWeight = FontWeight.Medium,
                maxLines = if (expanded) Int.MAX_VALUE else 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = if (expanded) 15.sp else 10.3.sp,
            )
        }
        Spacer(Modifier.width(8.dp))
        if (expanded && occurredLabel.isNotBlank()) {
            Text(
                occurredLabel,
                color = colors.textMuted,
                fontSize = 10.sp,
                lineHeight = 14.sp,
                modifier = Modifier.padding(top = 1.dp),
            )
        } else if (!expanded) Column(
            modifier = Modifier
                .height(42.dp)
                .padding(top = 1.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier
                    .size(6.5.dp)
                    .clip(CircleShape)
                    .background(color),
            )
            Text(
                occurredLabel,
                color = colors.textMuted,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

@Composable
internal fun DlaFlowNotificationInboxRow(
    colors: DlaFlowComposeColors,
    title: String,
    description: String,
    tone: String,
    occurredLabel: String,
    unreadLabel: String?,
    onClick: () -> Unit,
) {
    val unread = unreadLabel != null
    val shape = RoundedCornerShape(DlaFlowDimensions.panelRadius)
    val toneColor = notificationPresentationToneColor(colors, tone)

    Row(
        modifier = Modifier.fillMaxWidth()
            .heightIn(min = DlaFlowDimensions.minimumTouchTarget)
            .clip(shape)
            .background(colors.surface)
            .border(DlaFlowDimensions.borderWidth, if (unread) colors.primarySoftBorder else colors.border, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { unreadLabel?.let { stateDescription = it } }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        DlaFlowNotificationToneIcon(notificationPresentationIcon(title, description), toneColor)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = title,
                color = colors.textStrong,
                fontSize = 13.sp,
                lineHeight = 17.sp,
                fontWeight = if (unread) FontWeight.Bold else FontWeight.SemiBold,
            )
            if (description.isNotBlank()) {
                Text(
                    text = description,
                    color = colors.textMuted,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (occurredLabel.isNotBlank()) {
                Text(
                    text = occurredLabel,
                    color = colors.textMuted,
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                )
            }
        }
        if (unread) {
            Box(Modifier.padding(top = 5.dp).size(7.dp).background(colors.primary, CircleShape))
        }
    }
}


@Composable
internal fun DlaFlowNotificationEmptyRow(
    colors: DlaFlowComposeColors,
    title: String,
    subtitle: String,
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        DlaFlowIcon(Icons.Rounded.CheckCircle, colors.success, modifier = Modifier.size(38.dp))
        Spacer(Modifier.width(11.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = colors.textStrong, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
            Text(subtitle, color = colors.textMuted, fontSize = 11.sp, maxLines = 2, lineHeight = 15.sp)
        }
    }
}

@Composable
private fun DlaFlowNotificationToneIcon(icon: ImageVector, color: Color) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(color.copy(alpha = 0.13f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(18.5.dp),
        )
    }
}

private fun notificationPresentationIcon(title: String, description: String): ImageVector {
    val text = "$title $description".lowercase(Locale.ROOT)
    return when {
        "nowe zamówienie" in text || "nowe zamowienie" in text -> Icons.Rounded.ShoppingCart
        "wiadomo" in text || "klient" in text -> Icons.Rounded.ChatBubbleOutline
        "wysy" in text || "pacz" in text -> Icons.Rounded.LocalShipping
        "problem" in text || "błąd" in text || "blad" in text -> Icons.Rounded.Warning
        else -> Icons.Rounded.ShoppingCart
    }
}

private fun notificationPresentationToneColor(colors: DlaFlowComposeColors, tone: String): Color {
    return when (tone.lowercase(Locale.ROOT)) {
        "error" -> colors.danger
        "success" -> colors.success
        "warning", "attention" -> colors.warning
        else -> colors.primary
    }
}
