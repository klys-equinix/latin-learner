package com.example.latinlearner.ui.study

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment as UiAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.latinlearner.R
import com.example.latinlearner.data.StudyPrefs
import com.example.latinlearner.data.wordbase.ItemKind
import com.example.latinlearner.data.wordbase.WordContext
import com.example.latinlearner.data.wordbase.WordbaseItem
import com.example.latinlearner.text.tokenize
import com.example.latinlearner.ui.WordSheet
import com.example.latinlearner.fsrs.Grade
import com.example.latinlearner.ui.theme.ArtCraftExtraColors
import com.example.latinlearner.ui.theme.ArtCraftTypography

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyScreen(
    exam: ExamViewModel = viewModel(),
    wordbase: WordbaseViewModel = viewModel(),
) {
    var tab by rememberSaveable { mutableStateOf(0) }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        TopAppBar(
            title = {
                Text(
                    stringResource(R.string.study_title),
                    style = ArtCraftTypography.titleMedium,
                )
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
            ),
        )
        TabRow(
            selectedTabIndex = tab,
            containerColor = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.primary,
            divider = { HorizontalDivider(color = MaterialTheme.colorScheme.outline) },
        ) {
            Tab(
                selected = tab == 0,
                onClick = { tab = 0 },
                text = { Text(stringResource(R.string.study_tab_exam), style = ArtCraftTypography.labelMedium) },
                selectedContentColor = MaterialTheme.colorScheme.primary,
                unselectedContentColor = ArtCraftExtraColors.faint,
            )
            Tab(
                selected = tab == 1,
                onClick = { tab = 1 },
                text = { Text(stringResource(R.string.study_tab_wordbase), style = ArtCraftTypography.labelMedium) },
                selectedContentColor = MaterialTheme.colorScheme.primary,
                unselectedContentColor = ArtCraftExtraColors.faint,
            )
        }
        when (tab) {
            0 -> ExamTab(exam)
            else -> WordbaseTab(wordbase)
        }
    }
}

@Composable
private fun ExamTab(vm: ExamViewModel) {
    LaunchedEffect(Unit) { vm.reload() }
    vm.popup?.let { WordSheet(it, vm::dismissPopup) }
    Column(Modifier.fillMaxSize()) {
        NewPerDayRow(vm.newPerDay, vm::changeNewPerDay)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            ExamQueue(vm)
        }
    }
}

/** Stepper for the daily new-word cap. */
@Composable
private fun NewPerDayRow(value: Int, onChange: (Int) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = UiAlignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.exam_new_per_day, value),
            Modifier.weight(1f),
            style = ArtCraftTypography.labelMedium,
            color = ArtCraftExtraColors.muted,
        )
        TextButton(
            onClick = { onChange(value - NEW_PER_DAY_STEP) },
            enabled = value > StudyPrefs.MIN_NEW_PER_DAY,
        ) { Text("−", style = ArtCraftTypography.labelLarge) }
        TextButton(
            onClick = { onChange(value + NEW_PER_DAY_STEP) },
            enabled = value < StudyPrefs.MAX_NEW_PER_DAY,
        ) { Text("+", style = ArtCraftTypography.labelLarge) }
    }
}

private const val NEW_PER_DAY_STEP = 5

@Composable
private fun ExamQueue(vm: ExamViewModel) {
    val current = vm.current
    when {
        vm.loading -> Box(Modifier.fillMaxSize(), contentAlignment = UiAlignment.Center) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
        current == null -> Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = UiAlignment.Center) {
            Text(
                stringResource(R.string.exam_done),
                style = ArtCraftTypography.headlineSmall,
                color = ArtCraftExtraColors.muted,
            )
        }
        else -> Column(
            Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(R.string.exam_remaining, vm.queue.size),
                style = ArtCraftTypography.hudLabel,
                color = ArtCraftExtraColors.faint,
            )
            Card(
                Modifier.fillMaxWidth().weight(1f),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            ) {
                Column(
                    Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = UiAlignment.CenterHorizontally,
                ) {
                    val item = current.item
                    Text(
                        item.front,
                        style = ArtCraftTypography.serifTitle,
                        fontSize = 24.sp,
                        fontStyle = if (item.kind == ItemKind.IDIOM) FontStyle.Italic else FontStyle.Normal,
                        textAlign = TextAlign.Center,
                    )
                    item.lemma?.let {
                        Text(
                            stringResource(R.string.lemma_label) + ": " + it,
                            style = ArtCraftTypography.labelMedium,
                            color = ArtCraftExtraColors.faint,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                    if (vm.revealed) {
                        HorizontalDivider(
                            Modifier.padding(vertical = 16.dp),
                            color = MaterialTheme.colorScheme.outline,
                        )
                        Text(
                            item.back,
                            style = ArtCraftTypography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        )
                        item.lemmaTranslation?.let {
                            Text(
                                it,
                                style = ArtCraftTypography.bodyMedium,
                                color = ArtCraftExtraColors.muted,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                        if (item.note.isNotBlank()) {
                            Text(
                                item.note,
                                style = ArtCraftTypography.bodySmall,
                                color = ArtCraftExtraColors.faint,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(top = 8.dp),
                            )
                        }
                        if (item.lowConfidence) {
                            Text(
                                stringResource(R.string.low_confidence),
                                color = MaterialTheme.colorScheme.error,
                                style = ArtCraftTypography.labelSmall,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                        if (item.contexts.isNotEmpty()) {
                            HorizontalDivider(
                                Modifier.padding(vertical = 12.dp),
                                color = MaterialTheme.colorScheme.outline,
                            )
                            Text(
                                stringResource(R.string.context_heading),
                                style = ArtCraftTypography.hudLabel,
                                color = ArtCraftExtraColors.faint,
                            )
                            item.contexts.forEach { ctx ->
                                Text(
                                    contextText(ctx, vm::lookup),
                                    Modifier.padding(top = 8.dp),
                                    textAlign = TextAlign.Center,
                                    style = ArtCraftTypography.serifBody,
                                )
                            }
                        }
                    }
                }
            }
            TextButton(
                onClick = vm::removeCurrent,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    stringResource(R.string.exam_remove),
                    style = ArtCraftTypography.labelMedium,
                    color = ArtCraftExtraColors.faint,
                )
            }
            if (!vm.revealed) {
                Button(
                    onClick = vm::reveal,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                    ),
                ) {
                    Text(
                        stringResource(R.string.exam_show),
                        style = ArtCraftTypography.labelLarge,
                    )
                }
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GradeButton(stringResource(R.string.grade_again), vm.intervals[Grade.AGAIN], Modifier.weight(1f)) {
                        vm.answer(Grade.AGAIN)
                    }
                    GradeButton(stringResource(R.string.grade_hard), vm.intervals[Grade.HARD], Modifier.weight(1f)) {
                        vm.answer(Grade.HARD)
                    }
                    GradeButton(stringResource(R.string.grade_good), vm.intervals[Grade.GOOD], Modifier.weight(1f)) {
                        vm.answer(Grade.GOOD)
                    }
                    GradeButton(stringResource(R.string.grade_easy), vm.intervals[Grade.EASY], Modifier.weight(1f)) {
                        vm.answer(Grade.EASY)
                    }
                }
            }
        }
    }
}

/**
 * Phrase whose words are tappable (tap = dictionary lookup, as in the reader).
 * The studied word is bold.
 */
private fun contextText(ctx: WordContext, onWord: (String) -> Unit): AnnotatedString = buildAnnotatedString {
    var pos = 0
    tokenize(ctx.phrase).forEachIndexed { index, token ->
        append(ctx.phrase.substring(pos, token.start))
        val isStudied = token.start == ctx.hitStart
        withLink(LinkAnnotation.Clickable(tag = index.toString()) { onWord(token.key) }) {
            if (isStudied) {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(token.text) }
            } else {
                append(token.text)
            }
        }
        pos = token.end
    }
    append(ctx.phrase.substring(pos))
}

@Composable
private fun GradeButton(label: String, interval: String?, modifier: Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = modifier.height(64.dp),
        shape = RoundedCornerShape(8.dp),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
    ) {
        Column(horizontalAlignment = UiAlignment.CenterHorizontally) {
            Text(
                label,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                style = ArtCraftTypography.labelMedium,
                fontSize = 11.sp,
            )
            Text(
                interval.orEmpty(),
                maxLines = 1,
                style = ArtCraftTypography.labelSmall,
                color = ArtCraftExtraColors.faint,
            )
        }
    }
}

@Composable
private fun WordbaseTab(vm: WordbaseViewModel) {
    LaunchedEffect(Unit) { vm.reload() }
    val active = vm.items.filterNot { it.excluded }
    val removed = vm.items.filter { it.excluded }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
        item(key = "count") {
            Text(
                stringResource(R.string.wordbase_count, active.size),
                style = ArtCraftTypography.hudLabel,
                color = ArtCraftExtraColors.faint,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }
        if (active.isEmpty()) {
            item(key = "empty") {
                Text(
                    stringResource(R.string.wordbase_empty),
                    style = ArtCraftTypography.bodyMedium,
                    color = ArtCraftExtraColors.muted,
                )
            }
        }
        active.groupBy { it.firstChapter }.toSortedMap().forEach { (chapterId, list) ->
            item(key = "chapter-$chapterId") {
                val label = vm.chapterLabels[chapterId]
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp, bottom = 4.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = UiAlignment.CenterVertically,
                ) {
                    Text(
                        label?.let { "${it.textTitle} — ${stringResource(R.string.chapter_label, it.number)}" }.orEmpty(),
                        Modifier.weight(1f),
                        style = ArtCraftTypography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    TextButton(onClick = { vm.removeChapter(chapterId) }) {
                        Text(
                            stringResource(R.string.wordbase_remove_chapter),
                            style = ArtCraftTypography.labelSmall,
                            color = ArtCraftExtraColors.faint,
                        )
                    }
                }
            }
            items(list, key = { it.key }) { item ->
                WordRow(item, stringResource(R.string.wordbase_remove_item)) { vm.removeItem(item.key) }
            }
        }
        if (removed.isNotEmpty()) {
            item(key = "removed") {
                Text(
                    stringResource(R.string.wordbase_removed_heading),
                    Modifier.padding(top = 24.dp, bottom = 4.dp),
                    style = ArtCraftTypography.hudLabel,
                    color = ArtCraftExtraColors.faint,
                )
            }
            items(removed, key = { "removed-${it.key}" }) { item ->
                WordRow(item, stringResource(R.string.wordbase_restore)) { vm.restoreItem(item.key) }
            }
        }
    }
}

@Composable
private fun WordRow(item: WordbaseItem, actionLabel: String, onAction: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(8.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = UiAlignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                item.front,
                style = ArtCraftTypography.titleSmall,
                fontStyle = if (item.kind == ItemKind.IDIOM) FontStyle.Italic else FontStyle.Normal,
            )
            Text(
                item.back,
                style = ArtCraftTypography.bodyMedium,
                color = ArtCraftExtraColors.muted,
            )
            item.lemma?.let {
                Text(
                    "$it — ${item.lemmaTranslation.orEmpty()}",
                    style = ArtCraftTypography.labelSmall,
                    color = ArtCraftExtraColors.faint,
                )
            }
        }
        TextButton(onClick = onAction) {
            Text(
                actionLabel,
                style = ArtCraftTypography.labelSmall,
                color = ArtCraftExtraColors.faint,
            )
        }
    }
}
