package io.github.rayanekch.matoub.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import io.github.rayanekch.matoub.R
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import io.github.rayanekch.matoub.data.Album
import io.github.rayanekch.matoub.data.Library
import io.github.rayanekch.matoub.data.SearchHit
import io.github.rayanekch.matoub.data.Song
import io.github.rayanekch.matoub.play.PlayerViewModel
import androidx.media3.common.Player
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle

// ---------------------------------------------------------------------------
// Brand / palette atoms
// ---------------------------------------------------------------------------

fun blend(a: Color, b: Color, fraction: Float): Color = Color(
    red = a.red + (b.red - a.red) * fraction,
    green = a.green + (b.green - a.green) * fraction,
    blue = a.blue + (b.blue - a.blue) * fraction,
    alpha = a.alpha + (b.alpha - a.alpha) * fraction,
)

/** The gradient used behind hero and album/song headers (accent tinted at the top, fading into the page). */
@Composable
fun heroBrush(palette: AppColors = LocalAppColors.current): Brush =
    Brush.verticalGradient(
        0f to blend(palette.panel, palette.accent, 0.42f),
        0.62f to blend(palette.panel, palette.bg, 0.72f),
        1f to palette.bg,
    )

@Composable
fun SiteLogo(modifier: Modifier = Modifier, size: Dp = 36.dp) {
    val p = LocalAppColors.current
    Box(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "Logo Matoub Lounès" }
            .clip(RoundedCornerShape(size * 0.2667f))
            .background(p.accent),
        contentAlignment = Alignment.Center,
    ) {
        // Same Tifinagh yaz mask as the site's header logo (web/icons/yaz-mask.svg).
        Icon(
            painter = painterResource(R.drawable.ic_yaz),
            contentDescription = null,
            tint = p.onAccent,
            modifier = Modifier.fillMaxSize(0.64f),
        )
    }
}

@Composable
fun Cover(
    url: String?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 8.dp,
    contentDescription: String? = null,
    glyphSize: TextUnit = 22.sp,
) {
    val p = LocalAppColors.current
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .clip(shape)
            .background(p.elev),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.MusicNote,
            contentDescription = null,
            tint = p.muted.copy(alpha = 0.55f),
            modifier = Modifier.size((glyphSize.value + 8).dp),
        )
        if (!url.isNullOrBlank()) {
            val context = LocalContext.current
            AsyncImage(
                model = ImageRequest.Builder(context).data(url).crossfade(true).build(),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        }
    }
}

@Composable
fun RoundIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = LocalAppColors.current.muted,
    active: Boolean = false,
    enabled: Boolean = true,
    iconSize: Dp = 22.dp,
) {
    val p = LocalAppColors.current
    val color = when {
        !enabled -> p.muted.copy(alpha = 0.4f)
        active -> p.accentText
        else -> tint
    }
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        colors = IconButtonDefaults.iconButtonColors(contentColor = color, disabledContentColor = color),
    ) {
        Icon(icon, contentDescription = contentDescription, modifier = Modifier.size(iconSize), tint = color)
    }
}

@Composable
fun SiteButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    primary: Boolean = false,
    enabled: Boolean = true,
) {
    val p = LocalAppColors.current
    val shape = RoundedCornerShape(999.dp)
    val bg = if (primary) p.accent else Color.Transparent
    val fg = if (primary) p.onAccent else p.fg
    val border = if (primary) null else BorderStroke(1.dp, p.fg.copy(alpha = 0.42f))
    Row(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .then(if (border != null) Modifier.border(border, shape) else Modifier)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .alpha(if (enabled) 1f else 0.5f)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            color = fg,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The site's `.dlbtn` chip: outlined rounded rectangle with a small icon and bold label. */
@Composable
fun ToolChip(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    active: Boolean = false,
    enabled: Boolean = true,
) {
    val p = LocalAppColors.current
    val shape = RoundedCornerShape(12.dp)
    val bg = if (active) p.accent else Color.Transparent
    val fg = if (active) p.onAccent else p.fg
    val border = if (active) null else BorderStroke(1.dp, p.fg.copy(alpha = 0.42f))
    Row(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .then(if (border != null) Modifier.border(border, shape) else Modifier)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .alpha(if (enabled) 1f else 0.45f)
            .padding(horizontal = 11.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, color = fg, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
fun SiteTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    onSubmit: (() -> Unit)? = null,
    singleLine: Boolean = true,
    maxLength: Int = 60,
) {
    val p = LocalAppColors.current
    val shape = RoundedCornerShape(10.dp)
    BasicTextField(
        value = value,
        onValueChange = { if (it.length <= maxLength) onValueChange(it) },
        singleLine = singleLine,
        textStyle = TextStyle(color = p.fg, fontSize = 14.sp, fontWeight = FontWeight.Medium),
        cursorBrush = androidx.compose.ui.graphics.SolidColor(p.accent),
        keyboardOptions = KeyboardOptions(imeAction = if (singleLine) ImeAction.Done else ImeAction.Default),
        keyboardActions = KeyboardActions(onDone = { onSubmit?.invoke() }),
        modifier = modifier,
        decorationBox = { inner ->
            Box(
                modifier = Modifier
                    .clip(shape)
                    .background(p.elev)
                    .border(1.dp, p.fg.copy(alpha = 0.14f), shape)
                    .padding(horizontal = 12.dp, vertical = 11.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        color = p.muted,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                inner()
            }
        },
    )
}

@Composable
fun PillTab(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val p = LocalAppColors.current
    val shape = RoundedCornerShape(999.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (selected) p.fg else p.elev)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (selected) p.bg else p.fg,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
fun EqualizerBars(playing: Boolean, modifier: Modifier = Modifier) {
    val p = LocalAppColors.current
    val transition = rememberInfiniteTransition(label = "eq")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
        label = "eqPhase",
    )
    Canvas(modifier.size(16.dp)) {
        val gap = size.width * 0.18f
        val barW = (size.width - gap * 2) / 3f
        val t = if (playing) phase else 0.35f
        for (i in 0..2) {
            val wave = (kotlin.math.sin((t * 6.2831853f) + i * 2.1f) + 1f) / 2f
            val h = if (playing) size.height * (0.3f + 0.7f * wave) else size.height * (0.45f + 0.15f * i)
            val x = i * (barW + gap)
            drawRoundRect(
                color = p.accentHi,
                topLeft = Offset(x, size.height - h),
                size = Size(barW, h),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f),
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Top bar
// ---------------------------------------------------------------------------

enum class SiteSection { Home, Library, AllSongs, Artist, About }

@Composable
fun SiteTopBar(
    query: String,
    onQueryChange: (String) -> Unit,
    themeId: String,
    onOpenThemes: () -> Unit,
    onHome: () -> Unit,
    lyricsOnPlay: Boolean,
    onToggleLyricsOnPlay: () -> Unit,
    onNavigate: (SiteSection) -> Unit,
    onOpenQueue: () -> Unit,
    onOpenLibrary: () -> Unit,
    onBack: (() -> Unit)? = null,
    showBrand: Boolean = true,
    wide: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val p = LocalAppColors.current
    val focus = LocalFocusManager.current
    var menuOpen by remember { mutableStateOf(false) }
    val palette = paletteFor(themeId)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(p.panel)
            .padding(horizontal = if (wide) 16.dp else 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack, modifier = Modifier.size(38.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Retour",
                    tint = p.fg,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.width(2.dp))
        }
        if (showBrand) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(role = Role.Button, onClick = onHome)
                    .padding(2.dp),
            ) { SiteLogo() }
            Spacer(Modifier.width(8.dp))
        }
        // Search pill
        val searchShape = RoundedCornerShape(999.dp)
        Row(
            modifier = Modifier
                .weight(1f)
                .then(if (wide) Modifier.widthIn(max = 460.dp) else Modifier)
                .height(42.dp)
                .clip(searchShape)
                .background(p.elev)
                .border(1.dp, if (query.isNotEmpty()) p.fg.copy(alpha = 0.35f) else Color.Transparent, searchShape)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Search, contentDescription = null, tint = p.muted, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    Text(
                        text = "Rechercher un titre ou des paroles…",
                        color = p.muted,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(color = p.fg, fontSize = 14.sp, fontWeight = FontWeight.Medium),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(p.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange(""); focus.clearFocus() }, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Filled.Close, contentDescription = "Effacer la recherche", tint = p.muted, modifier = Modifier.size(18.dp))
                }
            }
        }
        Spacer(Modifier.width(8.dp))

        // Theme pill: palette icon + label (wide) + chevron + accent swatch
        val themeShape = RoundedCornerShape(999.dp)
        Row(
            modifier = Modifier
                .height(40.dp)
                .clip(themeShape)
                .border(1.dp, p.fg.copy(alpha = 0.35f), themeShape)
                .clickable(role = Role.Button, onClick = onOpenThemes)
                .padding(horizontal = if (wide) 12.dp else 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Palette, contentDescription = "Thème", tint = p.fg, modifier = Modifier.size(18.dp))
            if (wide) {
                Spacer(Modifier.width(7.dp))
                Text(
                    text = palette.label,
                    color = p.fg,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    modifier = Modifier.widthIn(max = 150.dp),
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(5.dp))
            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = p.fg, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
            Box(
                Modifier
                    .size(15.dp)
                    .clip(CircleShape)
                    .background(palette.accent)
                    .border(1.dp, p.fg.copy(alpha = 0.5f), CircleShape),
            )
        }

        if (wide) {
            Spacer(Modifier.width(8.dp))
            val lyricsShape = RoundedCornerShape(999.dp)
            Row(
                modifier = Modifier
                    .height(40.dp)
                    .clip(lyricsShape)
                    .border(1.dp, if (lyricsOnPlay) p.accent else p.fg.copy(alpha = 0.35f), lyricsShape)
                    .clickable(role = Role.Button, onClick = onToggleLyricsOnPlay)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Lyrics, contentDescription = null, tint = if (lyricsOnPlay) p.accentText else p.fg, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Paroles à la lecture", color = p.fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }
        Spacer(Modifier.width(4.dp))
        Box {
            IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Filled.MoreVert, contentDescription = "Menu", tint = p.fg, modifier = Modifier.size(22.dp))
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }, containerColor = p.elev) {
                SiteMenuItem("Ma bibliothèque", Icons.Filled.FavoriteBorder) {
                    menuOpen = false
                    onOpenLibrary()
                }
                SiteMenuItem("Toutes les chansons", Icons.Filled.QueueMusic) {
                    menuOpen = false
                    onNavigate(SiteSection.AllSongs)
                }
                SiteMenuItem("L’artiste", Icons.Filled.MusicNote) {
                    menuOpen = false
                    onNavigate(SiteSection.Artist)
                }
                SiteMenuItem("À propos et statistiques", Icons.Filled.Palette) {
                    menuOpen = false
                    onNavigate(SiteSection.About)
                }
                SiteMenuItem("File d’attente", Icons.Filled.QueueMusic) {
                    menuOpen = false
                    onOpenQueue()
                }
                SiteMenuItem(
                    text = if (lyricsOnPlay) "Paroles à la lecture : oui" else "Paroles à la lecture : non",
                    icon = if (lyricsOnPlay) Icons.Filled.Check else Icons.Filled.Lyrics,
                ) {
                    menuOpen = false
                    onToggleLyricsOnPlay()
                }
                SiteMenuItem("Thème…", Icons.Filled.Palette) {
                    menuOpen = false
                    onOpenThemes()
                }
            }
        }
    }
}

@Composable
fun SiteMenuItem(text: String, icon: ImageVector, onClick: () -> Unit) {
    val p = LocalAppColors.current
    DropdownMenuItem(
        text = { Text(text, color = p.fg, fontSize = 14.sp) },
        leadingIcon = { Icon(icon, contentDescription = null, tint = p.accentText, modifier = Modifier.size(20.dp)) },
        onClick = onClick,
    )
}

// ---------------------------------------------------------------------------
// Sorting pill
// ---------------------------------------------------------------------------

@Composable
fun SortDropdown(
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "Trier par",
    compact: Boolean = false,
) {
    val p = LocalAppColors.current
    var open by remember { mutableStateOf(false) }
    val currentLabel = options.firstOrNull { it.first == selected }?.second ?: options.firstOrNull()?.second ?: ""
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        if (!compact) {
            Text(label, color = p.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.width(8.dp))
        }
        Box {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(p.elev)
                    .clickable(role = Role.Button) { open = true }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(currentLabel, color = p.fg, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Spacer(Modifier.width(6.dp))
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = p.fg, modifier = Modifier.size(17.dp))
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = p.elev) {
                options.forEach { (value, text) ->
                    DropdownMenuItem(
                        text = { Text(text, color = p.fg, fontSize = 14.sp, fontWeight = if (value == selected) FontWeight.Bold else FontWeight.Normal) },
                        trailingIcon = {
                            if (value == selected) Icon(Icons.Filled.Check, contentDescription = null, tint = p.accentText, modifier = Modifier.size(18.dp))
                        },
                        onClick = {
                            open = false
                            onSelect(value)
                        },
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Headers
// ---------------------------------------------------------------------------

@Composable
fun HeroHeader(
    kind: String,
    title: String,
    meta: String,
    modifier: Modifier = Modifier,
    coverUrl: String? = null,
    coverSize: Dp = 132.dp,
    horizontal: Boolean = false,
    titleSize: TextUnit = 36.sp,
    content: @Composable () -> Unit = {},
) {
    val p = LocalAppColors.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(heroBrush(p)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 16.dp),
        ) {
            if (coverUrl != null && horizontal) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Cover(coverUrl, Modifier.size(coverSize), 6.dp, contentDescription = "Pochette de l’album")
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(kind.uppercase(), color = p.fg.copy(alpha = 0.92f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
                        Spacer(Modifier.height(3.dp))
                        Text(title, color = p.fg, fontSize = titleSize, fontWeight = FontWeight.Black, lineHeight = titleSize * 1.08f, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(6.dp))
                        Text(meta, color = p.fg.copy(alpha = 0.82f), fontSize = 13.sp, lineHeight = 18.sp)
                    }
                }
            } else {
                if (coverUrl != null) {
                    Cover(coverUrl, Modifier.size(coverSize), 6.dp, contentDescription = "Pochette de l’album")
                    Spacer(Modifier.height(14.dp))
                }
                Text(kind.uppercase(), color = p.fg.copy(alpha = 0.92f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
                Spacer(Modifier.height(4.dp))
                Text(title, color = p.fg, fontSize = titleSize, fontWeight = FontWeight.Black, lineHeight = titleSize * 1.08f, maxLines = 4, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(8.dp))
                Text(meta, color = p.fg.copy(alpha = 0.82f), fontSize = 13.sp, lineHeight = 18.sp)
            }
            Spacer(Modifier.height(4.dp))
            content()
        }
    }
}

@Composable
fun SectionHeading(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = LocalAppColors.current.fg,
        fontSize = 22.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-0.3).sp,
        modifier = modifier,
    )
}

// ---------------------------------------------------------------------------
// Song rows / album cards / library rows
// ---------------------------------------------------------------------------

@Composable
fun SongActionsMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    song: Song,
    isFavorite: Boolean,
    onFavorite: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onOpenSong: (() -> Unit)? = null,
    onOpenAlbum: (() -> Unit)? = null,
    onDownloadLyrics: (() -> Unit)? = null,
) {
    val p = LocalAppColors.current
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss, containerColor = p.elev) {
        SiteMenuItem("Lire juste après", Icons.AutoMirrored.Filled.PlaylistPlay) { onDismiss(); onPlayNext() }
        SiteMenuItem("Ajouter à la file d’attente", Icons.AutoMirrored.Filled.PlaylistAdd) { onDismiss(); onAddToQueue() }
        SiteMenuItem(
            if (isFavorite) "Retirer des favoris" else "Ajouter aux favoris",
            if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
        ) { onDismiss(); onFavorite() }
        SiteMenuItem("Ajouter à une playlist", Icons.Filled.PlaylistAdd) { onDismiss(); onAddToPlaylist() }
        if (onOpenSong != null) {
            SiteMenuItem("Ouvrir la chanson", Icons.Filled.Lyrics) { onDismiss(); onOpenSong() }
        }
        if (onOpenAlbum != null) {
            SiteMenuItem("Ouvrir l’album", Icons.Filled.Album) { onDismiss(); onOpenAlbum() }
        }
        if (onDownloadLyrics != null && song.hasLyrics) {
            SiteMenuItem("Télécharger les paroles (.txt)", Icons.Filled.Download) { onDismiss(); onDownloadLyrics() }
        }
    }
}

/**
 * A track row, matching the site's `.trow`: index/equalizer, title, optional album column / subtitle and duration.
 * Tapping a row plays it; the lyrics icon opens the song page; the "⋯" menu carries the quick actions.
 */
@Composable
fun SongRow(
    song: Song,
    albumTitle: String,
    albumYear: Int,
    index: Int?,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onFavorite: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    modifier: Modifier = Modifier,
    showAlbumColumn: Boolean = false,
    showSubtitle: Boolean = true,
    showFavorite: Boolean = false,
    onOpenSong: (() -> Unit)? = null,
    onOpenAlbum: (() -> Unit)? = null,
    onDownloadLyrics: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val p = LocalAppColors.current
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(32.dp), contentAlignment = Alignment.CenterStart) {
            when {
                isCurrent -> {
                    if (isPlaying) EqualizerBars(true, Modifier.size(16.dp))
                    else Icon(Icons.Filled.PlayArrow, contentDescription = "En cours", tint = p.accentText, modifier = Modifier.size(18.dp))
                }
                index != null -> Text("$index", color = p.muted, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = song.title,
                color = if (isCurrent) p.accentText else p.fg,
                fontSize = 15.sp,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (showSubtitle && albumTitle.isNotBlank()) {
                Text(
                    text = albumTitle + (if (albumYear > 0) " · $albumYear" else ""),
                    color = p.muted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (showAlbumColumn && albumTitle.isNotBlank()) {
            Column(Modifier.weight(0.7f).padding(start = 8.dp)) {
                Text(
                    text = albumTitle,
                    color = p.muted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (albumYear > 0) Text("$albumYear", color = p.muted.copy(alpha = 0.8f), fontSize = 11.sp)
            }
        }
        if (onOpenSong != null && song.hasLyrics) {
            IconButton(onClick = onOpenSong, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Filled.Lyrics, contentDescription = "Ouvrir les paroles", tint = p.muted, modifier = Modifier.size(19.dp))
            }
        }
        if (trailing != null) {
            trailing()
        }
        if (showFavorite) {
            IconButton(onClick = onFavorite, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = if (isFavorite) "Retirer des favoris" else "Ajouter aux favoris",
                    tint = if (isFavorite) p.accent else p.muted,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
        Text(
            text = if (song.instrumental) "Instr." else fmtTimeSec(song.durationSec),
            color = p.muted,
            fontSize = 12.sp,
            maxLines = 1,
            modifier = Modifier.padding(start = 2.dp, end = 2.dp),
        )
        Box {
            IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Filled.MoreVert, contentDescription = "Plus d’actions", tint = p.muted, modifier = Modifier.size(19.dp))
            }
            SongActionsMenu(
                expanded = menuOpen,
                onDismiss = { menuOpen = false },
                song = song,
                isFavorite = isFavorite,
                onFavorite = onFavorite,
                onPlayNext = onPlayNext,
                onAddToQueue = onAddToQueue,
                onAddToPlaylist = onAddToPlaylist,
                onOpenSong = onOpenSong,
                onOpenAlbum = onOpenAlbum,
                onDownloadLyrics = onDownloadLyrics,
            )
        }
    }
}

/** A pill-style tool action used inside library rows (site's `.toolbtn`). */
@Composable
fun SmallToolButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    danger: Boolean = false,
) {
    val p = LocalAppColors.current
    val shape = RoundedCornerShape(999.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(p.elev)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = if (danger) Color(0xFFFF8B8B) else p.fg, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(5.dp))
        }
        Text(text, color = if (danger) Color(0xFFFF8B8B) else p.fg, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
fun AlbumCard(
    album: Album,
    library: Library,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalAppColors.current
    val totalSec = library.albumDurationSec(album)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(p.elev)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(10.dp),
    ) {
        Cover(album.cover, Modifier.fillMaxWidth().aspectRatio(1f), 6.dp, contentDescription = "Pochette de ${album.title}")
        Spacer(Modifier.height(9.dp))
        Text(
            text = album.title,
            color = p.fg,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            lineHeight = 18.sp,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = buildString {
                if (album.year > 0) append(album.year).append(" · ")
                append(songCountLabelSite(album.songIds.size)).append(" · ").append(fmtTotal(totalSec))
            },
            color = p.muted,
            fontSize = 11.sp,
            lineHeight = 15.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Search hit row with highlighted title and matching lyric snippet. */
@Composable
fun SearchResultRow(
    hit: SearchHit,
    library: Library,
    query: String,
    isCurrent: Boolean,
    onClick: () -> Unit,
    onPlay: () -> Unit,
) {
    val p = LocalAppColors.current
    val song = library.songById[hit.songId] ?: return
    val album = library.albumById[song.albumId]
    val snippet = song.lyricLines.getOrNull(hit.lineIndex)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(p.elev)
                .clickable(role = Role.Button, onClick = onPlay),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = "Lire", tint = p.fg, modifier = Modifier.size(21.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = highlightText(song.title, query, if (isCurrent) p.accentText else p.fg, p.accent.copy(alpha = 0.32f), p.accentText),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = buildString {
                    append(album?.title ?: "")
                    if (album != null && album.year > 0) append(" · ${album.year}")
                },
                color = p.muted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!snippet.isNullOrBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = highlightText(snippet, query, p.fg.copy(alpha = 0.84f), p.accent.copy(alpha = 0.30f), p.accentText),
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = if (song.instrumental) "Instr." else fmtTimeSec(song.durationSec),
            color = p.muted,
            fontSize = 12.sp,
        )
    }
}

/** Annotated text with the query's matching terms highlighted (Kabyle-folded matching via Library.highlightRanges). */
fun highlightText(source: String, query: String, base: Color, background: Color, highlight: Color) = buildAnnotatedString {
    val ranges = Library.highlightRanges(source, query)
    append(source)
    addStyle(SpanStyle(color = base), 0, source.length)
    for (r in ranges) {
        if (r.first < 0 || r.last >= source.length || r.first > r.last) continue
        addStyle(SpanStyle(color = highlight, background = background, fontWeight = FontWeight.Bold), r.first, r.last + 1)
    }
}

// ---------------------------------------------------------------------------
// Seek bar and bottom player
// ---------------------------------------------------------------------------

@Composable
fun SiteSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    fillColor: Color? = null,
    thumbColor: Color? = null,
) {
    val p = LocalAppColors.current
    var widthPx by remember { mutableFloatStateOf(1f) }
    val clamped = value.coerceIn(0f, 1f)
    val active = fillColor ?: p.accent
    val thumb = thumbColor ?: p.fg
    Canvas(
        modifier = modifier
            .height(24.dp)
            .onSizeChanged { widthPx = it.width.coerceAtLeast(1).toFloat() }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    onValueChange((down.position.x / widthPx).coerceIn(0f, 1f))
                    drag(down.id) { change ->
                        onValueChange((change.position.x / widthPx).coerceIn(0f, 1f))
                        change.consume()
                    }
                }
            },
    ) {
        val cy = size.height / 2f
        val trackH = 4.dp.toPx()
        val r = 5.5.dp.toPx()
        val start = r
        val end = size.width - r
        val usable = (end - start).coerceAtLeast(1f)
        drawRoundRect(
            color = p.fg.copy(alpha = if (enabled) 0.2f else 0.1f),
            topLeft = Offset(start, cy - trackH / 2f),
            size = Size(usable, trackH),
            cornerRadius = CornerRadius(trackH, trackH),
        )
        val x = start + usable * clamped
        if (clamped > 0f) {
            drawRoundRect(
                color = active.copy(alpha = if (enabled) 1f else 0.35f),
                topLeft = Offset(start, cy - trackH / 2f),
                size = Size((x - start).coerceAtLeast(0f), trackH),
                cornerRadius = CornerRadius(trackH, trackH),
            )
        }
        drawCircle(color = thumb.copy(alpha = if (enabled) 1f else 0.4f), radius = r, center = Offset(x, cy))
    }
}

@Composable
fun SiteBottomPlayer(
    library: Library?,
    currentSongId: Int?,
    isPlaying: Boolean,
    isBuffering: Boolean,
    positionMs: Long,
    durationMs: Long,
    favorites: Set<Int>,
    shuffle: Boolean,
    repeatMode: Int,
    muted: Boolean,
    queueSize: Int,
    onOpenSong: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onSkipBy: (Long) -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onOpenQueue: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleMute: () -> Unit,
    modifier: Modifier = Modifier,
    navigationPadding: Boolean = true,
) {
    val p = LocalAppColors.current
    val song = currentSongId?.let { library?.songById?.get(it) }
    val album = song?.let { library?.albumById?.get(it.albumId) }
    val isFav = song != null && song.id in favorites
    val duration = durationMs.coerceAtLeast(1L)
    val progress = (positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(p.elev)
            .then(if (navigationPadding) Modifier.navigationBarsPadding() else Modifier)
            .padding(top = 1.dp),
    ) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))
        // Row 1: track / song, favorite & add
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = song != null, onClick = onOpenSong),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (song != null) {
                    Cover(album?.cover, Modifier.size(44.dp), 6.dp, contentDescription = null)
                } else {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(p.panel),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("♪", color = p.accent, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = song?.title ?: "Choisissez une chanson pour commencer",
                        color = if (song != null) (if (isPlaying) p.accentText else p.fg) else p.fg,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (song != null && album != null) {
                        Text(
                            text = album.title + (if (album.year > 0) " · ${album.year}" else ""),
                            color = p.muted,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            RoundIconButton(
                icon = if (isFav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                contentDescription = if (isFav) "Retirer des favoris" else "Ajouter aux favoris",
                onClick = onToggleFavorite,
                enabled = song != null,
                active = isFav,
                tint = if (isFav) p.accent else p.muted,
                modifier = Modifier.size(38.dp),
                iconSize = 20.dp,
            )
            RoundIconButton(
                icon = Icons.Filled.PlaylistAdd,
                contentDescription = "Ajouter à une playlist",
                onClick = onAddToPlaylist,
                enabled = song != null,
                modifier = Modifier.size(38.dp),
                iconSize = 20.dp,
            )
            RoundIconButton(
                icon = Icons.Filled.QueueMusic,
                contentDescription = "File d’attente",
                onClick = onOpenQueue,
                modifier = Modifier.size(38.dp),
                iconSize = 21.dp,
            )
        }

        // Row 2: transport controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundIconButton(
                icon = Icons.Filled.Shuffle,
                contentDescription = "Aléatoire",
                onClick = onToggleShuffle,
                active = shuffle,
                tint = if (shuffle) p.accentText else p.muted,
                modifier = Modifier.size(38.dp),
                iconSize = 19.dp,
            )
            RoundIconButton(
                icon = Icons.Filled.SkipPrevious,
                contentDescription = "Précédent",
                onClick = onPrevious,
                tint = p.fg,
                modifier = Modifier.size(42.dp),
                iconSize = 26.dp,
            )
            Spacer(Modifier.width(4.dp))
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(p.fg)
                    .clickable(role = Role.Button, onClick = onTogglePlay),
                contentAlignment = Alignment.Center,
            ) {
                if (isBuffering && song != null) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = p.bg, strokeWidth = 2.dp)
                } else {
                    Icon(
                        imageVector = if (isPlaying && song != null) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Lecture",
                        tint = p.bg,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
            Spacer(Modifier.width(4.dp))
            RoundIconButton(
                icon = Icons.Filled.SkipNext,
                contentDescription = "Suivant",
                onClick = onNext,
                tint = p.fg,
                modifier = Modifier.size(42.dp),
                iconSize = 26.dp,
            )
            RoundIconButton(
                icon = if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                contentDescription = "Répétition",
                onClick = onCycleRepeat,
                active = repeatMode != Player.REPEAT_MODE_OFF,
                tint = if (repeatMode != Player.REPEAT_MODE_OFF) p.accentText else p.muted,
                modifier = Modifier.size(38.dp),
                iconSize = 19.dp,
            )
            Spacer(Modifier.weight(1f))
            if (queueSize > 0) {
                Box(contentAlignment = Alignment.TopEnd) {
                    RoundIconButton(
                        icon = Icons.Filled.QueueMusic,
                        contentDescription = "File d’attente",
                        onClick = onOpenQueue,
                        modifier = Modifier.size(38.dp),
                        iconSize = 20.dp,
                    )
                    Box(
                        modifier = Modifier
                            .padding(top = 3.dp, end = 2.dp)
                            .clip(CircleShape)
                            .background(p.accent)
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    ) {
                        Text("$queueSize", color = p.onAccent, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            RoundIconButton(
                icon = if (muted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                contentDescription = if (muted) "Rétablir le son" else "Couper le son",
                onClick = onToggleMute,
                active = muted,
                tint = p.muted,
                modifier = Modifier.size(38.dp),
                iconSize = 20.dp,
            )
        }

        // Row 3: seek
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = fmtTime(positionMs),
                color = p.muted,
                fontSize = 11.sp,
                modifier = Modifier.width(38.dp),
            )
            SiteSlider(
                value = progress,
                onValueChange = { fraction -> if (durationMs > 0) onSeek((fraction * durationMs).toLong()) },
                enabled = song != null && durationMs > 0,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = fmtTime(if (song != null) durationMs else 0L),
                color = p.muted,
                fontSize = 11.sp,
                textAlign = TextAlign.End,
                modifier = Modifier.width(38.dp),
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Native app shell: compact top bar, mini player, resume banner
// ---------------------------------------------------------------------------

/**
 * The app's compact per-screen top bar: back arrow (pushed screens) or the
 * Tifinagh mark (tabs), the screen title, and one overflow menu that holds the
 * app-level actions the site kept in its hamburger.
 */
@Composable
fun AppTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    showLogo: Boolean = true,
    lyricsOnPlay: Boolean = false,
    onToggleLyricsOnPlay: () -> Unit = {},
    onOpenThemes: () -> Unit = {},
    onOpenQueue: () -> Unit = {},
    onOpenCache: () -> Unit = {},
    onOpenArtist: () -> Unit = {},
    onOpenAbout: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val p = LocalAppColors.current
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack, modifier = Modifier.size(44.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Retour",
                    tint = p.fg,
                    modifier = Modifier.size(23.dp),
                )
            }
        } else if (showLogo) {
            Box(Modifier.padding(start = 6.dp)) { SiteLogo(size = 30.dp) }
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = title,
            color = p.fg,
            fontSize = 20.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = (-0.3).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Box {
            IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(44.dp)) {
                Icon(
                    imageVector = Icons.Filled.MoreVert,
                    contentDescription = "Plus d’options",
                    tint = p.fg,
                    modifier = Modifier.size(23.dp),
                )
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }, containerColor = p.elev) {
                SiteMenuItem("File d’attente", Icons.Filled.QueueMusic) {
                    menuOpen = false
                    onOpenQueue()
                }
                SiteMenuItem("Thème…", Icons.Filled.Palette) {
                    menuOpen = false
                    onOpenThemes()
                }
                SiteMenuItem("Cache hors ligne…", Icons.Filled.CloudDownload) {
                    menuOpen = false
                    onOpenCache()
                }
                SiteMenuItem(
                    text = if (lyricsOnPlay) "Paroles à la lecture : oui" else "Paroles à la lecture : non",
                    icon = if (lyricsOnPlay) Icons.Filled.Check else Icons.Filled.Lyrics,
                ) {
                    menuOpen = false
                    onToggleLyricsOnPlay()
                }
                SiteMenuItem("L’artiste", Icons.Filled.MusicNote) {
                    menuOpen = false
                    onOpenArtist()
                }
                SiteMenuItem("À propos et statistiques", Icons.Filled.Info) {
                    menuOpen = false
                    onOpenAbout()
                }
            }
        }
    }
}

/**
 * The docked mini player: a thin progress line over one compact row. It only
 * exists while a track is loaded, so the shell never shows an empty bar.
 */
@Composable
fun MiniPlayer(
    song: Song,
    album: Album?,
    isPlaying: Boolean,
    isBuffering: Boolean,
    positionMs: Long,
    durationMs: Long,
    onOpen: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalAppColors.current
    val progress = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    Column(modifier.fillMaxWidth().background(p.elev)) {
        Box(Modifier.fillMaxWidth().height(2.dp).background(p.line)) {
            Box(Modifier.fillMaxWidth(progress).height(2.dp).background(p.accent))
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .clickable(role = Role.Button, onClick = onOpen)
                .padding(start = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Cover(album?.cover, Modifier.size(42.dp), 7.dp, contentDescription = null)
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    color = if (isPlaying) p.accentText else p.fg,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = album?.title ?: "Matoub Lounès",
                    color = p.muted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onTogglePlay, modifier = Modifier.size(44.dp)) {
                if (isBuffering) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = p.fg, strokeWidth = 2.dp)
                } else {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Lecture",
                        tint = p.fg,
                        modifier = Modifier.size(27.dp),
                    )
                }
            }
            IconButton(onClick = onNext, modifier = Modifier.size(44.dp)) {
                Icon(
                    imageVector = Icons.Filled.SkipNext,
                    contentDescription = "Suivant",
                    tint = p.fg,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}

/** The launch-time "pick up where you left off" card, visible until acted on. */
@Composable
fun ResumeBanner(
    song: Song,
    album: Album?,
    positionMs: Long,
    onResume: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalAppColors.current
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .clip(shape)
            .background(p.elev)
            .border(1.dp, p.line, shape)
            .padding(start = 14.dp, end = 4.dp, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = "REPRENDRE L’ÉCOUTE",
                color = p.accentText,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = song.title,
                color = p.fg,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = buildString {
                    if (!album?.title.isNullOrBlank()) append(album?.title)
                    if (positionMs > 3000L) {
                        if (isNotEmpty()) append(" · ")
                        append("à ${fmtTime(positionMs)}")
                    }
                },
                color = p.muted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        SiteButton(
            text = "Reprendre",
            onClick = onResume,
            icon = Icons.Filled.PlayArrow,
            primary = true,
        )
        IconButton(onClick = onDismiss, modifier = Modifier.size(40.dp)) {
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = "Ignorer la reprise",
                tint = p.muted,
                modifier = Modifier.size(19.dp),
            )
        }
    }
}
