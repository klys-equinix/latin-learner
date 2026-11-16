package com.example.latinlearner.ui

import androidx.compose.foundation.clickable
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.example.latinlearner.data.IdiomEntity
import com.example.latinlearner.data.VerseEntity
import com.example.latinlearner.text.Token
import com.example.latinlearner.text.tokenize

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(viewModel: ReaderViewModel = viewModel()) {
    val pagerState = rememberPagerState(pageCount = { 3 })
    val listStates = List(3) { rememberLazyListState() }
    val titles = listOf(R.string.page_latin, R.string.page_machine, R.string.page_literary)

    // Keep scroll position aligned across pages.
    LaunchedEffect(pagerState, listStates) {
        var previous = pagerState.currentPage
        snapshotFlow { pagerState.settledPage }.collect { page ->
            if (page != previous) {
                listStates[page].scrollToItem(listStates[previous].firstVisibleItemIndex)
                previous = page
            }
        }
    }
    // A new chapter starts at the top.
    LaunchedEffect(viewModel.chapter) { listStates.forEach { it.scrollToItem(0) } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        ChapterPicker(viewModel)
                        Text(
                            stringResource(titles[pagerState.currentPage]) +
                                "  (${pagerState.currentPage + 1}/3)",
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                },
            )
        },
    ) { padding ->
        HorizontalPager(state = pagerState, modifier = Modifier.padding(padding).fillMaxSize()) { page ->
            when (page) {
                0 -> LatinPage(viewModel, listStates[0])
                1 -> TranslationPage(viewModel.verses, listStates[1]) { it.machineTranslation }
                else -> TranslationPage(viewModel.verses, listStates[2]) { it.literaryTranslation }
            }
        }
    }

    viewModel.popup?.let { WordSheet(it, viewModel::dismissPopup) }
}

@Composable
private fun ChapterPicker(viewModel: ReaderViewModel) {
    var open by remember { mutableStateOf(false) }
    TextButton(onClick = { open = true }) {
        Text(stringResource(R.string.chapter_label, viewModel.chapter) + " ▾")
    }
    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
        for (c in 1..viewModel.chapterCount) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.chapter_label, c)) },
                onClick = {
                    open = false
                    viewModel.selectChapter(c)
                },
            )
        }
    }
}

@Composable
private fun TranslationPage(
    verses: List<VerseEntity>,
    state: LazyListState,
    text: (VerseEntity) -> String,
) {
    LazyColumn(state = state, modifier = Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
        items(verses, key = { it.id }) { verse ->
            Row(Modifier.padding(vertical = 6.dp)) {
                VerseNumber(verse.verse, onClick = null)
                Text(text(verse), Modifier.padding(start = 8.dp), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@Composable
private fun LatinPage(viewModel: ReaderViewModel, state: LazyListState) {
    LazyColumn(state = state, modifier = Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
        items(viewModel.verses, key = { it.id }) { verse ->
            val expanded = viewModel.expandedVerseId == verse.id
            Column(Modifier.padding(vertical = 6.dp)) {
                Row {
                    VerseNumber(verse.verse) { viewModel.toggleVerse(verse.id) }
                    LatinText(
                        verse,
                        viewModel.idiomsByVerse[verse.id].orEmpty(),
                        Modifier.padding(start = 8.dp),
                    ) { token -> viewModel.onWordTap(verse, token) }
                }
                if (expanded) VerseCard(verse)
            }
        }
    }
}

@Composable
private fun VerseNumber(number: Int, onClick: (() -> Unit)?) {
    val base = Modifier.padding(top = 2.dp)
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = if (onClick != null) base.clickable(onClick = onClick) else base,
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
    modifier: Modifier,
    onWord: (Token) -> Unit,
) {
    val tokens = remember(verse.id) { tokenize(verse.latin) }
    val text: AnnotatedString = remember(verse.id, idioms) {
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
        }
    }
    Text(text, modifier, style = MaterialTheme.typography.bodyLarge)
}

@Composable
private fun VerseCard(verse: VerseEntity) {
    Card(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.machine_label), style = MaterialTheme.typography.labelMedium)
            Text(verse.machineTranslation)
            HorizontalDivider()
            Text(stringResource(R.string.literary_label), style = MaterialTheme.typography.labelMedium)
            Text(verse.literaryTranslation)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WordSheet(popup: WordPopup, onDismiss: () -> Unit) {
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
