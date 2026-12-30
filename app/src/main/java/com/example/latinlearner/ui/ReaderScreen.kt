package com.example.latinlearner.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import com.example.latinlearner.R
import com.example.latinlearner.data.ChapterEntity
import com.example.latinlearner.data.IdiomEntity
import com.example.latinlearner.data.TextEntity
import com.example.latinlearner.data.VerseEntity
import com.example.latinlearner.data.wordbase.WeeklyProgress
import com.example.latinlearner.text.Token
import com.example.latinlearner.text.tokenize
import com.example.latinlearner.ui.theme.ArtCraftExtraColors
import com.example.latinlearner.ui.theme.ArtCraftTypography

/** Pages of the reader. The modern translation page exists only for texts that have one. */
private enum class ReaderPage(val title: Int) {
    LATIN(R.string.page_latin),
    MODERN(R.string.page_modern),
    LITERARY(R.string.page_literary),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(viewModel: ReaderViewModel = viewModel(), onOpenSettings: () -> Unit = {}) {
    val hasModern = viewModel.texts.firstOrNull { it.id == viewModel.textId }?.hasModernTranslation == true
    val pages = if (hasModern) listOf(ReaderPage.LATIN, ReaderPage.MODERN, ReaderPage.LITERARY)
    else listOf(ReaderPage.LATIN, ReaderPage.LITERARY)
    val pagerState = rememberPagerState(pageCount = { pages.size })
    val listStates = List(ReaderPage.entries.size) { rememberLazyListState() }
    val readIds by viewModel.readVerseIds.collectAsState()
    val weeklyProgress by viewModel.weeklyProgress.collectAsState()
    val missingModern = stringResource(R.string.modern_missing)

    // The page may fall out of range when the text changes.
    LaunchedEffect(pages) { if (pagerState.currentPage >= pages.size) pagerState.scrollToPage(0) }

    // Keep scroll position aligned across pages.
    LaunchedEffect(pages) {
        var previous = pagerState.currentPage
        snapshotFlow { pagerState.settledPage }.collect { page ->
            val before = pages.getOrNull(previous)
            val now = pages.getOrNull(page)
            if (before != null && now != null && page != previous) {
                listStates[now.ordinal].scrollToItem(listStates[before.ordinal].firstVisibleItemIndex)
            }
            previous = page
        }
    }
    // A new chapter starts at the top.
    LaunchedEffect(viewModel.chapterId) { listStates.forEach { it.scrollToItem(0) } }
    // Verses scrolled fully above the viewport count as read (tracked on the Latin page).
    LaunchedEffect(viewModel.chapterId) {
        val chapterId = viewModel.chapterId
        snapshotFlow { listStates[ReaderPage.LATIN.ordinal].firstVisibleItemIndex }
            .collect { viewModel.markPassed(chapterId, it) }
    }

    val scope = rememberCoroutineScope()
    var menuOpen by remember { mutableStateOf(false) }
    var chapterSheet by remember { mutableStateOf(false) }
    val currentTitle = viewModel.texts.firstOrNull { it.id == viewModel.textId }?.title
        ?: stringResource(R.string.app_name)

    BackHandler(enabled = menuOpen) { menuOpen = false }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                Column {
                    TopAppBar(
                        windowInsets = WindowInsets.statusBars,
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                        ),
                        navigationIcon = {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(
                                    Icons.Filled.Menu,
                                    contentDescription = stringResource(R.string.menu_open),
                                    tint = MaterialTheme.colorScheme.onBackground,
                                )
                            }
                        },
                        title = {
                            Text(
                                currentTitle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = ArtCraftTypography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                        },
                        actions = {
                            FilledTonalButton(
                                onClick = { chapterSheet = true },
                                modifier = Modifier.padding(end = 8.dp),
                                shape = RoundedCornerShape(8.dp),
                            ) {
                                Text(
                                    stringResource(R.string.chapter_label, viewModel.chapterNumber) + " ▾",
                                    style = ArtCraftTypography.labelMedium,
                                )
                            }
                        },
                    )
                    TabRow(
                        selectedTabIndex = pagerState.currentPage,
                        containerColor = MaterialTheme.colorScheme.background,
                        contentColor = MaterialTheme.colorScheme.primary,
                        divider = {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        },
                    ) {
                        pages.forEachIndexed { i, page ->
                            Tab(
                                selected = pagerState.currentPage == i,
                                onClick = { scope.launch { pagerState.animateScrollToPage(i) } },
                                text = {
                                    Text(
                                        stringResource(page.title),
                                        style = ArtCraftTypography.labelMedium,
                                    )
                                },
                                selectedContentColor = MaterialTheme.colorScheme.primary,
                                unselectedContentColor = ArtCraftExtraColors.faint,
                            )
                        }
                    }
                    weeklyProgress?.let { WeeklyProgressBar(it) }
                }
            },
        ) { padding ->
            HorizontalPager(state = pagerState, modifier = Modifier.padding(padding).fillMaxSize()) { page ->
                when (pages.getOrNull(page)) {
                    ReaderPage.LATIN -> LatinPage(viewModel, listStates[ReaderPage.LATIN.ordinal], readIds)
                    ReaderPage.MODERN -> TranslationPage(viewModel.verses, listStates[ReaderPage.MODERN.ordinal], readIds) {
                        it.modernTranslation ?: missingModern
                    }
                    ReaderPage.LITERARY -> TranslationPage(viewModel.verses, listStates[ReaderPage.LITERARY.ordinal], readIds) {
                        it.literaryTranslation
                    }
                    null -> Unit
                }
            }
        }

        // Dimmed scrim behind the floating menu; tap to dismiss.
        AnimatedVisibility(visible = menuOpen, enter = fadeIn(), exit = fadeOut()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.4f))
                    .clickable { menuOpen = false },
            )
        }

        // Text selection panel floating at the left edge, clear of the screen edges.
        AnimatedVisibility(
            visible = menuOpen,
            enter = slideInHorizontally { -it } + fadeIn(),
            exit = slideOutHorizontally { -it } + fadeOut(),
            modifier = Modifier.align(Alignment.CenterStart),
        ) {
            TextDrawerContent(
                texts = viewModel.texts,
                progress = viewModel.progress,
                current = viewModel.textId,
                onPick = { picked ->
                    menuOpen = false
                    viewModel.selectText(picked, listStates[ReaderPage.LATIN.ordinal].lastScreenVerseIds(viewModel.verses))
                },
                onOpenSettings = {
                    menuOpen = false
                    onOpenSettings()
                },
            )
        }
    }

    if (chapterSheet) {
        ChapterSheet(viewModel.chapters, viewModel.chapterId, { chapterSheet = false }) { picked ->
            chapterSheet = false
            viewModel.selectChapter(picked, listStates[ReaderPage.LATIN.ordinal].lastScreenVerseIds(viewModel.verses))
        }
    }
    viewModel.popup?.let { WordSheet(it, viewModel::dismissPopup) }
}

/** Weekly goal progress bar shown under the reader tabs. */
@Composable
private fun WeeklyProgressBar(progress: WeeklyProgress) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Text(
            stringResource(R.string.weekly_progress, progress.readCount, progress.goal),
            style = ArtCraftTypography.labelSmall,
            color = ArtCraftExtraColors.faint,
        )
        Box(
            Modifier
                .fillMaxWidth()
                .padding(top = 4.dp)
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(progress.fraction())
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
    }
}

/** Verses on screen when the list sits on its last screen; empty otherwise. */
private fun LazyListState.lastScreenVerseIds(verses: List<VerseEntity>): List<Int> =
    if (canScrollForward) emptyList()
    else layoutInfo.visibleItemsInfo.mapNotNull { verses.getOrNull(it.index)?.id }

/** Floating left-edge panel listing texts; each row fills like a progress bar as it is read.
 *  A settings entry sits at the bottom. */
@Composable
private fun TextDrawerContent(
    texts: List<TextEntity>,
    progress: Map<Int, TextProgress>,
    current: Int,
    onPick: (Int) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val fillColor = MaterialTheme.colorScheme.primaryContainer
    val currentColor = MaterialTheme.colorScheme.primary
    Surface(
        shape = RoundedCornerShape(16.dp),
        shadowElevation = 12.dp,
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .padding(start = 12.dp, top = 16.dp, end = 48.dp, bottom = 16.dp)
            .width(300.dp)
            .fillMaxHeight(),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 16.dp)) {
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    stringResource(R.string.text_select),
                    Modifier.padding(vertical = 8.dp),
                    style = ArtCraftTypography.hudLabel,
                    color = ArtCraftExtraColors.faint,
                )
                texts.forEach { text ->
                    val textProgress = progress[text.id] ?: TextProgress(0, 0)
                    val fraction = textProgress.readFraction()
                    val shape = RoundedCornerShape(8.dp)
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(trackColor)
                            .drawBehind {
                                val fillWidth = size.width * fraction
                                drawRect(color = fillColor, size = Size(fillWidth, size.height))
                            }
                            .then(
                                if (text.id == current) Modifier.border(1.5.dp, currentColor, shape)
                                else Modifier.border(1.dp, MaterialTheme.colorScheme.outline, shape)
                            )
                            .clickable { onPick(text.id) },
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Text(
                                text.title,
                                style = ArtCraftTypography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                stringResource(R.string.text_progress, textProgress.read, textProgress.total),
                                style = ArtCraftTypography.labelSmall,
                                color = ArtCraftExtraColors.faint,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                    }
                }
            }
            HorizontalDivider(
                Modifier.padding(vertical = 8.dp),
                color = MaterialTheme.colorScheme.outline,
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onOpenSettings() }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Filled.Settings,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = ArtCraftExtraColors.faint,
                )
                Text(
                    stringResource(R.string.nav_settings),
                    Modifier.padding(start = 8.dp),
                    style = ArtCraftTypography.labelMedium,
                    color = ArtCraftExtraColors.muted,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChapterSheet(chapters: List<ChapterEntity>, current: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Text(
            stringResource(R.string.chapter_select),
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            style = ArtCraftTypography.hudLabel,
            color = ArtCraftExtraColors.faint,
        )
        LazyVerticalGrid(
            columns = GridCells.Adaptive(64.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            gridItems(chapters, key = { it.id }) { c ->
                val selected = c.id == current
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (selected) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    border = if (!selected) androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    else null,
                    modifier = Modifier.clickable { onPick(c.id) },
                ) {
                    Text(
                        c.number.toString(),
                        Modifier.fillMaxWidth().padding(vertical = 14.dp),
                        textAlign = TextAlign.Center,
                        style = ArtCraftTypography.labelLarge,
                    )
                }
            }
        }
    }
}

/** Background of a verse row: expanded tint, subtle when read, transparent otherwise. Animated. */
@Composable
private fun verseBackground(isRead: Boolean, expanded: Boolean): Color {
    val target = when {
        expanded -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        isRead -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        else -> Color.Transparent
    }
    return animateColorAsState(target, tween(350), label = "verseBackground").value
}

/** Text color of a verse: dimmed when read. Animated. */
@Composable
private fun verseTextColor(isRead: Boolean): Color {
    val target = if (isRead) ArtCraftExtraColors.faint
    else MaterialTheme.colorScheme.onBackground
    return animateColorAsState(target, tween(350), label = "verseText").value
}

@Composable
private fun TranslationPage(
    verses: List<VerseEntity>,
    state: LazyListState,
    readIds: Set<Int>,
    text: (VerseEntity) -> String,
) {
    LazyColumn(state = state, modifier = Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
        items(verses, key = { it.id }) { verse ->
            val isRead = verse.id in readIds
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp)
                    .background(verseBackground(isRead, expanded = false), RoundedCornerShape(8.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                VerseNumber(verse.verse, selected = false)
                Text(
                    text(verse),
                    Modifier.padding(start = 12.dp),
                    color = verseTextColor(isRead),
                    style = ArtCraftTypography.serifBody,
                )
            }
        }
    }
}

@Composable
private fun LatinPage(viewModel: ReaderViewModel, state: LazyListState, readIds: Set<Int>) {
    LazyColumn(state = state, modifier = Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
        items(viewModel.verses, key = { it.id }) { verse ->
            val expanded = viewModel.expandedVerseId == verse.id
            val isRead = verse.id in readIds
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp)
                    .background(verseBackground(isRead, expanded), RoundedCornerShape(8.dp))
                    .combinedClickable(
                        onClick = { viewModel.toggleVerse(verse.id) },
                        onLongClick = { if (isRead) viewModel.unmarkVerse(verse.id) },
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Row {
                    VerseNumber(verse.verse, selected = expanded)
                    LatinText(
                        verse,
                        viewModel.idiomsByVerse[verse.id].orEmpty(),
                        viewModel.selectedWord?.takeIf { it.verseId == verse.id }?.start,
                        verseTextColor(isRead),
                        Modifier.padding(start = 12.dp),
                    ) { token -> viewModel.onWordTap(verse, token) }
                }
                if (expanded) VerseCard(verse)
            }
        }
    }
}

@Composable
private fun VerseNumber(number: Int, selected: Boolean) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (selected) MaterialTheme.colorScheme.primary
        else Color.Transparent,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary
        else ArtCraftExtraColors.faint,
        border = if (!selected) androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        else null,
        modifier = Modifier.padding(top = 3.dp),
    ) {
        Text(
            number.toString(),
            Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            style = ArtCraftTypography.labelSmall,
            fontSize = 10.sp,
        )
    }
}

@Composable
private fun LatinText(
    verse: VerseEntity,
    idioms: List<IdiomEntity>,
    selectedStart: Int?,
    color: Color,
    modifier: Modifier,
    onWord: (Token) -> Unit,
) {
    val tokens = remember(verse.id) { tokenize(verse.latin) }
    val highlight = MaterialTheme.colorScheme.tertiaryContainer
    val text: AnnotatedString = remember(verse.id, idioms, selectedStart) {
        buildAnnotatedString {
            var pos = 0
            tokens.forEachIndexed { index, token ->
                append(verse.latin.substring(pos, token.start))
                withLink(LinkAnnotation.Clickable(tag = index.toString()) { onWord(tokens[index]) }) {
                    append(token.text)
                }
                pos = token.end
            }
            append(verse.latin.substring(pos))
            idioms.forEach { idiom ->
                addStyle(SpanStyle(textDecoration = TextDecoration.Underline), idiom.startChar, idiom.endChar)
            }
            tokens.firstOrNull { it.start == selectedStart }?.let {
                addStyle(
                    SpanStyle(background = highlight, fontWeight = FontWeight.Bold),
                    it.start, it.end,
                )
            }
        }
    }
    Text(text, modifier, color = color, style = ArtCraftTypography.serifBody)
}

@Composable
private fun VerseCard(verse: VerseEntity) {
    Card(
        Modifier.fillMaxWidth().padding(top = 8.dp),
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        ),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            verse.modernTranslation?.let { modern ->
                Text(
                    stringResource(R.string.modern_label),
                    style = ArtCraftTypography.hudLabel,
                    color = ArtCraftExtraColors.faint,
                )
                Text(modern, style = ArtCraftTypography.bodyMedium)
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            }
            Text(
                stringResource(R.string.literary_label),
                style = ArtCraftTypography.hudLabel,
                color = ArtCraftExtraColors.faint,
            )
            Text(verse.literaryTranslation, style = ArtCraftTypography.serifBody)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WordSheet(popup: WordPopup, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            popup.idiom?.let { idiom ->
                Text(
                    stringResource(R.string.idiom_heading),
                    style = ArtCraftTypography.hudLabel,
                    color = ArtCraftExtraColors.faint,
                )
                Text(idiom.latin, style = ArtCraftTypography.serifTitle)
                Text(idiom.translation, fontWeight = FontWeight.Bold, style = ArtCraftTypography.bodyLarge)
                if (idiom.note.isNotBlank()) {
                    Text(idiom.note, style = ArtCraftTypography.bodySmall, color = ArtCraftExtraColors.muted)
                }
                HorizontalDivider(Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outline)
            }
            Text(
                stringResource(R.string.word_heading),
                style = ArtCraftTypography.hudLabel,
                color = ArtCraftExtraColors.faint,
            )
            val info = popup.wordInfo
            if (info == null) {
                Text(popup.word, style = ArtCraftTypography.serifTitle)
                Text(stringResource(R.string.unknown_word), color = ArtCraftExtraColors.muted)
            } else {
                Text(
                    "${stringResource(R.string.form_label)}: ${info.form}",
                    style = ArtCraftTypography.serifBody,
                    fontStyle = FontStyle.Italic,
                )
                Text(info.formTranslation, fontWeight = FontWeight.Bold, style = ArtCraftTypography.bodyLarge)
                Text(
                    "${stringResource(R.string.lemma_label)}: ${info.headword} — ${info.lemmaTranslation}",
                    style = ArtCraftTypography.bodyMedium,
                    color = ArtCraftExtraColors.muted,
                )
                if (info.lowConfidence) {
                    Text(
                        stringResource(R.string.low_confidence),
                        color = MaterialTheme.colorScheme.error,
                        style = ArtCraftTypography.labelSmall,
                    )
                }
            }
        }
    }
}
