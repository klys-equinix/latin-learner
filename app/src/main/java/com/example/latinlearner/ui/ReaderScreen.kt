package com.example.latinlearner.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TextButton
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.latinlearner.R
import com.example.latinlearner.data.ChapterEntity
import com.example.latinlearner.data.IdiomEntity
import com.example.latinlearner.data.TextEntity
import com.example.latinlearner.data.VerseEntity
import com.example.latinlearner.text.Token
import com.example.latinlearner.text.tokenize

/** Pages of the reader. The machine translation page exists only for texts that have one. */
private enum class ReaderPage(val title: Int) {
    LATIN(R.string.page_latin),
    MACHINE(R.string.page_machine),
    LITERARY(R.string.page_literary),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(viewModel: ReaderViewModel = viewModel()) {
    val hasMachine = viewModel.texts.firstOrNull { it.id == viewModel.textId }?.hasMachineTranslation == true
    val pages = if (hasMachine) listOf(ReaderPage.LATIN, ReaderPage.MACHINE, ReaderPage.LITERARY)
    else listOf(ReaderPage.LATIN, ReaderPage.LITERARY)
    val pagerState = rememberPagerState(pageCount = { pages.size })
    val listStates = List(ReaderPage.entries.size) { rememberLazyListState() }
    val readIds by viewModel.readVerseIds.collectAsState()
    val missingMachine = stringResource(R.string.machine_missing)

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
    var textSheet by remember { mutableStateOf(false) }
    var chapterSheet by remember { mutableStateOf(false) }
    val currentTitle = viewModel.texts.firstOrNull { it.id == viewModel.textId }?.title
        ?: stringResource(R.string.app_name)

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        TextButton(onClick = { textSheet = true }) {
                            Text(
                                "$currentTitle ▾",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                    actions = {
                        FilledTonalButton(
                            onClick = { chapterSheet = true },
                            modifier = Modifier.padding(end = 8.dp),
                        ) { Text(stringResource(R.string.chapter_label, viewModel.chapterNumber) + " ▾") }
                    },
                )
                TabRow(selectedTabIndex = pagerState.currentPage) {
                    pages.forEachIndexed { i, page ->
                        Tab(
                            selected = pagerState.currentPage == i,
                            onClick = { scope.launch { pagerState.animateScrollToPage(i) } },
                            text = { Text(stringResource(page.title)) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        HorizontalPager(state = pagerState, modifier = Modifier.padding(padding).fillMaxSize()) { page ->
            when (pages.getOrNull(page)) {
                ReaderPage.LATIN -> LatinPage(viewModel, listStates[ReaderPage.LATIN.ordinal], readIds)
                ReaderPage.MACHINE -> TranslationPage(viewModel.verses, listStates[ReaderPage.MACHINE.ordinal], readIds) {
                    it.machineTranslation ?: missingMachine
                }
                ReaderPage.LITERARY -> TranslationPage(viewModel.verses, listStates[ReaderPage.LITERARY.ordinal], readIds) {
                    it.literaryTranslation
                }
                null -> Unit
            }
        }
    }

    if (textSheet) {
        TextSheet(viewModel.texts, viewModel.progress, viewModel.textId, { textSheet = false }) { picked ->
            textSheet = false
            viewModel.selectText(picked, listStates[ReaderPage.LATIN.ordinal].lastScreenVerseIds(viewModel.verses))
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

/** Verses on screen when the list sits on its last screen; empty otherwise. */
private fun LazyListState.lastScreenVerseIds(verses: List<VerseEntity>): List<Int> =
    if (canScrollForward) emptyList()
    else layoutInfo.visibleItemsInfo.mapNotNull { verses.getOrNull(it.index)?.id }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TextSheet(
    texts: List<TextEntity>,
    progress: Map<Int, TextProgress>,
    current: Int,
    onDismiss: () -> Unit,
    onPick: (Int) -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Text(
            stringResource(R.string.text_select),
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            style = MaterialTheme.typography.titleMedium,
        )
        Column(
            Modifier.padding(horizontal = 16.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            texts.forEach { text ->
                val p = progress[text.id] ?: TextProgress(0, 0)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (text.id == current) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth().clickable { onPick(text.id) },
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text(text.title, style = MaterialTheme.typography.titleSmall)
                        Text(
                            stringResource(R.string.text_progress, p.read, p.total),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChapterSheet(chapters: List<ChapterEntity>, current: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Text(
            stringResource(R.string.chapter_select),
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            style = MaterialTheme.typography.titleMedium,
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
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (selected) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clickable { onPick(c.id) },
                ) {
                    Text(
                        c.number.toString(),
                        Modifier.fillMaxWidth().padding(vertical = 14.dp),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }
    }
}

/** Background of a verse row: expanded tint, gray when read, transparent otherwise. Animated. */
@Composable
private fun verseBackground(isRead: Boolean, expanded: Boolean): Color {
    val target = when {
        expanded -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        isRead -> MaterialTheme.colorScheme.surfaceVariant
        else -> Color.Transparent
    }
    return animateColorAsState(target, tween(350), label = "verseBackground").value
}

/** Text color of a verse: dimmed when read. Animated. */
@Composable
private fun verseTextColor(isRead: Boolean): Color {
    val target = if (isRead) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
    else MaterialTheme.colorScheme.onSurface
    return animateColorAsState(target, tween(350), label = "verseText").value
}

@Composable
private fun TranslationPage(
    verses: List<VerseEntity>,
    state: LazyListState,
    readIds: Set<Int>,
    text: (VerseEntity) -> String,
) {
    LazyColumn(state = state, modifier = Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
        items(verses, key = { it.id }) { verse ->
            val isRead = verse.id in readIds
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .background(verseBackground(isRead, expanded = false), RoundedCornerShape(12.dp))
                    .padding(8.dp),
            ) {
                VerseNumber(verse.verse, selected = false)
                Text(
                    text(verse),
                    Modifier.padding(start = 8.dp),
                    color = verseTextColor(isRead),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
    }
}

@Composable
private fun LatinPage(viewModel: ReaderViewModel, state: LazyListState, readIds: Set<Int>) {
    LazyColumn(state = state, modifier = Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
        items(viewModel.verses, key = { it.id }) { verse ->
            val expanded = viewModel.expandedVerseId == verse.id
            val isRead = verse.id in readIds
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .background(verseBackground(isRead, expanded), RoundedCornerShape(12.dp))
                    .combinedClickable(
                        onClick = { viewModel.toggleVerse(verse.id) },
                        onLongClick = { if (isRead) viewModel.unmarkVerse(verse.id) },
                    )
                    .padding(8.dp),
            ) {
                Row {
                    VerseNumber(verse.verse, selected = expanded)
                    LatinText(
                        verse,
                        viewModel.idiomsByVerse[verse.id].orEmpty(),
                        viewModel.selectedWord?.takeIf { it.verseId == verse.id }?.start,
                        verseTextColor(isRead),
                        Modifier.padding(start = 8.dp),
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
        shape = RoundedCornerShape(8.dp),
        color = if (selected) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.secondaryContainer,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary
        else MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier.padding(top = 2.dp),
    ) {
        Text(
            number.toString(),
            Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelLarge,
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
            for (i in idioms) {
                addStyle(SpanStyle(textDecoration = TextDecoration.Underline), i.startChar, i.endChar)
            }
            tokens.firstOrNull { it.start == selectedStart }?.let {
                addStyle(
                    SpanStyle(background = highlight, fontWeight = FontWeight.Bold),
                    it.start, it.end,
                )
            }
        }
    }
    Text(text, modifier, color = color, style = MaterialTheme.typography.bodyLarge)
}

@Composable
private fun VerseCard(verse: VerseEntity) {
    Card(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            verse.machineTranslation?.let { machine ->
                Text(stringResource(R.string.machine_label), style = MaterialTheme.typography.labelMedium)
                Text(machine)
                HorizontalDivider()
            }
            Text(stringResource(R.string.literary_label), style = MaterialTheme.typography.labelMedium)
            Text(verse.literaryTranslation)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WordSheet(popup: WordPopup, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            popup.idiom?.let { idiom ->
                Text(stringResource(R.string.idiom_heading), style = MaterialTheme.typography.labelMedium)
                Text(idiom.latin, fontStyle = FontStyle.Italic)
                Text(idiom.translation, fontWeight = FontWeight.Bold)
                if (idiom.note.isNotBlank()) Text(idiom.note, style = MaterialTheme.typography.bodySmall)
                HorizontalDivider(Modifier.padding(vertical = 6.dp))
            }
            Text(stringResource(R.string.word_heading), style = MaterialTheme.typography.labelMedium)
            val info = popup.wordInfo
            if (info == null) {
                Text(popup.word, fontStyle = FontStyle.Italic)
                Text(stringResource(R.string.unknown_word))
            } else {
                Text("${stringResource(R.string.form_label)}: ${info.form}", fontStyle = FontStyle.Italic)
                Text(info.formTranslation, fontWeight = FontWeight.Bold)
                Text("${stringResource(R.string.lemma_label)}: ${info.headword} — ${info.lemmaTranslation}")
                if (info.lowConfidence) {
                    Text(
                        stringResource(R.string.low_confidence),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}
