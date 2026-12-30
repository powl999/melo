/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.screens

import androidx.compose.foundation.layout.Box
import `in`.melo.presentation.components.ListScrollBar
import `in`.melo.presentation.components.MeloTopBar
import android.content.Context
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import `in`.melo.MeloModel
import `in`.melo.R
import `in`.melo.data.librivox.Audiobook
import `in`.melo.data.librivox.AudiobookBookmark
import `in`.melo.data.librivox.AudiobookProgress
import `in`.melo.data.librivox.AudiobookSummary
import `in`.melo.data.librivox.LibriVox
import `in`.melo.presentation.components.ListeningShelfPlaceholder
import `in`.melo.presentation.components.ListeningStatusCard
import `in`.melo.presentation.components.MeloButton
import `in`.melo.presentation.components.MeloButtonSize
import `in`.melo.presentation.components.MeloButtonStyle
import `in`.melo.presentation.components.MiniPlayerHeight
import `in`.melo.presentation.components.SmartImage
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.presentation.navigation.Screen
import `in`.melo.presentation.navigation.navigateSafely
import `in`.melo.ui.theme.MeloLayout
import `in`.melo.ui.theme.artworkOutline
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import `in`.melo.presentation.components.MeloTextField
import `in`.melo.presentation.components.MeloProgressBar

/** Pages and books already fetched, so going back and forth between them does not load them again. */
private object AudiobookCache {
    val pages = HashMap<String, Pair<List<AudiobookSummary>, Boolean>>()
    val books = object : LinkedHashMap<String, Audiobook>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Audiobook>?) = size > 12
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudiobooksScreen(
    model: MeloModel,
    navController: NavHostController,
    /** A tab of the bar (podcasts off): no way back, and room left for the bar under the list. */
    asTab: Boolean = false,
    tabPadding: androidx.compose.foundation.layout.PaddingValues = PaddingValues(),
) {
    val context = LocalContext.current
    val resources = androidx.compose.ui.platform.LocalResources.current
    val bookmarks by remember { AudiobookProgress.bookmarks(context) }.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    val term = query.trim()
    val cached = AudiobookCache.pages[term]
    var books by remember(term) { mutableStateOf(cached?.first.orEmpty()) }
    var hasMore by remember(term) { mutableStateOf(cached?.second ?: false) }
    var loading by remember(term) { mutableStateOf(cached == null) }
    var loadingMore by remember { mutableStateOf(false) }
    var failed by remember(term) { mutableStateOf(false) }
    var retry by rememberSaveable { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val brutal = `in`.melo.ui.theme.isBrutalDesign()

    LaunchedEffect(term, retry) {
        if (AudiobookCache.pages[term] != null && !failed) return@LaunchedEffect
        loading = true
        failed = false
        try {
            if (term.isNotEmpty()) delay(400)
            val page = LibriVox.search(term)
            books = page.books
            hasMore = page.hasMore
            AudiobookCache.pages[term] = page.books to page.hasMore
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            failed = true
        } finally {
            loading = false
        }
    }

    `in`.melo.presentation.components.MeloPageScaffold(
        topBar = {
            MeloTopBar(
                title = { Text(stringResource(R.string.audiobooks_title)) },
                navigationIcon = {
                    if (!asTab) `in`.melo.presentation.components.MeloIconButton(icon = MeloIcons.ArrowBack, contentDescription = stringResource(R.string.podcasts_back), onClick = { navController.navigateUp() })
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = innerPadding.calculateTopPadding() + 8.dp, bottom = tabPadding.calculateBottomPadding() + 38.dp + MiniPlayerHeight),
            verticalArrangement = Arrangement.spacedBy(if (`in`.melo.ui.theme.isMaterialDesign() || brutal) 0.dp else MeloLayout.Space3),
        ) {
            item(key = "audiobook_search") {
                MeloTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = MeloLayout.PageGutter).padding(top = if (brutal) 6.dp else 0.dp, bottom = if (brutal) 10.dp else 0.dp),
                    singleLine = true,
                    shape = CircleShape,
                    leadingIcon = { Icon(MeloIcons.Search, contentDescription = null) },
                    trailingIcon = if (query.isNotEmpty()) {
                        { `in`.melo.presentation.components.MeloRowIconButton(onClick = { query = "" }) { Icon(MeloIcons.Close, stringResource(R.string.action_cancel)) } }
                    } else null,
                    placeholder = { Text(stringResource(R.string.audiobooks_search_hint)) },
                )
            }
            if (term.isEmpty() && bookmarks.isNotEmpty()) {
                item(key = "audiobook_continue") {
                    Column(
                        Modifier.padding(bottom = if (brutal) 10.dp else 0.dp),
                        verticalArrangement = Arrangement.spacedBy(if (brutal) `in`.melo.presentation.brutal.BrutalHeadingGap else MeloLayout.Space3),
                    ) {
                        `in`.melo.presentation.components.MeloSectionHeader(stringResource(R.string.audiobooks_continue))
                        if (brutal) `in`.melo.presentation.brutal.BrutalShelf(bookmarks.map { mark ->
                            `in`.melo.presentation.brutal.BrutalCard(mark.book.id, mark.book.title, mark.book.author, mark.book.coverUrl, icon = MeloIcons.LibraryMusic,
                                onClick = { navController.navigateSafely(Screen.AudiobookDetail.createRoute(mark.book.id)) })
                        }) else LazyRow(
                            contentPadding = PaddingValues(horizontal = MeloLayout.PageGutter),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(bookmarks, key = { "continue:${it.book.id}" }) { mark ->
                                ContinueCard(mark) { navController.navigateSafely(Screen.AudiobookDetail.createRoute(mark.book.id)) }
                            }
                        }
                    }
                }
            }
            item(key = "audiobook_list_title") {
                `in`.melo.presentation.components.MeloSectionHeader(
                    stringResource(if (term.isEmpty()) R.string.audiobooks_popular else R.string.audiobooks_results),
                )
            }
            when {
                loading && books.isEmpty() -> item(key = "audiobooks_loading") {
                    ListeningShelfPlaceholder(label = stringResource(R.string.audiobooks_loading))
                }
                failed && books.isEmpty() -> item(key = "audiobooks_error") {
                    ListeningStatusCard(
                        title = stringResource(R.string.audiobooks_error_title),
                        message = stringResource(R.string.audiobooks_error_body),
                        action = stringResource(R.string.podcasts_retry),
                        onAction = { retry += 1 },
                        modifier = Modifier.padding(horizontal = MeloLayout.PageGutter),
                    )
                }
                books.isEmpty() -> item(key = "audiobooks_empty") {
                    ListeningStatusCard(
                        title = stringResource(R.string.audiobooks_no_results_title),
                        message = stringResource(R.string.audiobooks_no_results_body),
                        action = stringResource(R.string.action_cancel),
                        onAction = { query = "" },
                        modifier = Modifier.padding(horizontal = MeloLayout.PageGutter),
                    )
                }
            }
            itemsIndexed(books, key = { _, book -> "book:${book.id}" }) { index, book ->
                `in`.melo.presentation.components.RowSlot(index, books.size) { BookRow(book) { navController.navigateSafely(Screen.AudiobookDetail.createRoute(book.id)) } }
            }
            if (hasMore && books.isNotEmpty()) item(key = "audiobooks_more") {
                Column(Modifier.fillMaxWidth().padding(top = if (`in`.melo.ui.theme.isMaterialDesign() || brutal) 16.dp else 0.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    MeloButton(
                        text = stringResource(if (loadingMore) R.string.podcasts_loading_more else R.string.podcasts_load_more),
                        enabled = !loadingMore,
                        size = MeloButtonSize.Medium,
                        style = MeloButtonStyle.Tonal,
                        onClick = {
                            loadingMore = true
                            scope.launch {
                                try {
                                    val next = LibriVox.search(term, page = books.size / LibriVox.PAGE_SIZE + 1)
                                    books = (books + next.books).distinctBy(AudiobookSummary::id)
                                    hasMore = next.hasMore && next.books.isNotEmpty()
                                    AudiobookCache.pages[term] = books to hasMore
                                } catch (cancelled: CancellationException) {
                                    throw cancelled
                                } catch (_: Exception) {
                                    model.ui.sendToast(resources.getString(R.string.audiobooks_error_body))
                                } finally {
                                    loadingMore = false
                                }
                            }
                        },
                    )
                }
            }
            item(key = "audiobook_credit") {
                Text(
                    stringResource(R.string.audiobooks_credit),
                    modifier = Modifier.padding(horizontal = MeloLayout.PageGutter, vertical = MeloLayout.Space2),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun BookRow(book: AudiobookSummary, onClick: () -> Unit) {
    if (`in`.melo.ui.theme.isMaterialDesign()) {
        `in`.melo.presentation.material.GoogleArtworkRow(book.title, listOf(book.author, runtimeLabel(book.runtime)).filter(String::isNotBlank).joinToString(" · "), book.coverUrl, onClick)
        return
    }
    if (`in`.melo.ui.theme.isBrutalDesign()) {
        `in`.melo.presentation.brutal.BrutalArtworkRow(
            book.title, listOf(book.author, runtimeLabel(book.runtime)).filter(String::isNotBlank).joinToString(" · "), book.coverUrl, onClick, icon = MeloIcons.LibraryMusic,
        )
        return
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = MeloLayout.PageGutter, vertical = 6.dp)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space3),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SmartImage(
            model = book.coverUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            shape = MeloLayout.ArtworkShape,
            modifier = Modifier.size(64.dp).artworkOutline(MeloLayout.ArtworkShape),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(book.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val details = listOf(book.author, runtimeLabel(book.runtime)).filter(String::isNotBlank).joinToString(" · ")
            if (details.isNotEmpty()) {
                Text(details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun ContinueCard(mark: AudiobookBookmark, onClick: () -> Unit) {
    Column(
        Modifier
            .width(132.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        SmartImage(
            model = mark.book.coverUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            shape = MeloLayout.CardShape,
            modifier = Modifier.fillMaxWidth().aspectRatio(1f).artworkOutline(MeloLayout.CardShape),
        )
        Text(mark.book.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(mark.book.author, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun AudiobookDetailScreen(model: MeloModel, navController: NavHostController, bookId: String) {
    val context = LocalContext.current
    var book by remember(bookId) { mutableStateOf(AudiobookCache.books[bookId]) }
    var loading by remember(bookId) { mutableStateOf(book == null) }
    var failed by remember(bookId) { mutableStateOf(false) }
    var retry by rememberSaveable(bookId) { mutableIntStateOf(0) }
    var expanded by rememberSaveable(bookId) { mutableStateOf(false) }
    val bookmarks by remember { AudiobookProgress.bookmarks(context) }.collectAsStateWithLifecycle()
    val bookmark = bookmarks.firstOrNull { it.book.id == bookId }
    val playback by model.player.state.collectAsStateWithLifecycle()
    val playingChapter = playback.track?.id?.let(LibriVox::chapterOf)?.takeIf { it.first == bookId }?.second

    LaunchedEffect(bookId, retry) {
        if (book != null) return@LaunchedEffect
        loading = true
        failed = false
        try {
            book = LibriVox.book(bookId)?.also { AudiobookCache.books[bookId] = it }
            failed = book == null
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            failed = true
        } finally {
            loading = false
        }
    }

    val google = `in`.melo.ui.theme.isMaterialDesign()
    val brutal = `in`.melo.ui.theme.isBrutalDesign()
    val inset = if (google || brutal) Modifier.padding(horizontal = 16.dp, vertical = 6.dp) else Modifier
    val body: androidx.compose.foundation.lazy.LazyListScope.(Audiobook) -> Unit = { shown ->
            item(key = "book_play") {
                val resumeAt = bookmark?.let { mark -> shown.chapters.indexOfFirst { it.fileName == mark.fileName }.takeIf { it >= 0 } }
                Column(inset, verticalArrangement = Arrangement.spacedBy(MeloLayout.Space2)) {
                    MeloButton(
                        text = if (resumeAt != null && bookmark != null) {
                            stringResource(R.string.audiobooks_resume, shown.chapters[resumeAt].title, clock(bookmark.positionMs))
                        } else stringResource(R.string.audiobooks_start),
                        icon = MeloIcons.PlayArrow,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            if (resumeAt != null && bookmark != null) playBook(context, model, shown, resumeAt, bookmark.positionMs)
                            else playBook(context, model, shown, 0, 0)
                        },
                    )
                    if (resumeAt != null && bookmark != null) {
                        val listened = (shown.chapters.take(resumeAt).sumOf { it.durationSec ?: 0 } * 1000L + bookmark.positionMs)
                        val total = shown.chapters.sumOf { it.durationSec ?: 0 } * 1000L
                        if (total > 0) {
                            MeloProgressBar(
                                progress = { (listened.toFloat() / total).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        MeloButton(
                            text = stringResource(R.string.audiobooks_start_over),
                            style = MeloButtonStyle.Text,
                            size = MeloButtonSize.Medium,
                            onClick = { playBook(context, model, shown, 0, 0) },
                        )
                    }
                }
            }
            if (shown.description.isNotBlank()) item(key = "book_description") {
                Text(
                    shown.description,
                    modifier = inset
                        .fillMaxWidth()
                        .animateContentSize()
                        .clickable(onClickLabel = stringResource(if (expanded) R.string.audiobooks_show_less else R.string.audiobooks_show_more)) {
                            expanded = !expanded
                        },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = if (expanded) Int.MAX_VALUE else 4,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            item(key = "book_chapters_title") {
                if (google) `in`.melo.presentation.material.GoogleSectionHeader(stringResource(R.string.audiobooks_chapters))
                else if (brutal) `in`.melo.presentation.brutal.BrutalHeading(stringResource(R.string.audiobooks_chapters))
                else Text(stringResource(R.string.audiobooks_chapters), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            }
            itemsIndexed(shown.chapters, key = { _, chapter -> chapter.fileName }) { index, chapter ->
                val current = chapter.fileName == (playingChapter ?: bookmark?.fileName)
                `in`.melo.presentation.components.RowSlot(index, shown.chapters.size) { ChapterRow(
                    number = index + 1,
                    title = chapter.title,
                    duration = chapter.durationSec?.let { clock(it * 1000L) }.orEmpty(),
                    current = current,
                    onClick = {
                        // The chapter the bookmark is in resumes; any other starts from its beginning.
                        val at = if (bookmark?.fileName == chapter.fileName) bookmark.positionMs else 0L
                        playBook(context, model, shown, index, at)
                    },
                ) }
            }
            item(key = "book_credit") {
                Text(
                    stringResource(R.string.audiobooks_credit),
                    modifier = inset.padding(vertical = MeloLayout.Space2),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
    }
    if (brutal) {
        val listState = androidx.compose.foundation.lazy.rememberLazyListState()
        val settings by model.ui.settings.collectAsStateWithLifecycle()
        val palette = rememberPagePalette(book?.coverUrl.takeIf { settings.detailPageTint }, `in`.melo.ui.theme.LocalMeloDarkTheme.current)
        `in`.melo.presentation.brutal.BrutalDetailPage(
            title = book?.title ?: stringResource(R.string.audiobooks_title),
            pair = `in`.melo.presentation.brutal.brutalCoverBand(palette.seed.takeIf { settings.detailPageTint }),
            listState = listState,
            onBack = { navController.navigateUp() },
            bottomPadding = MiniPlayerHeight + 24.dp,
            header = {
                book?.let { shown ->
                    `in`.melo.presentation.brutal.BrutalCoverHeader(
                        shown.coverUrl, shown.title, shown.author,
                        listOf(
                            pluralStringResource(R.plurals.audiobooks_chapter_count, shown.chapters.size, shown.chapters.size),
                            runtimeLabel(shown.runtime), languageName(shown.language),
                        ).filter(String::isNotBlank).joinToString(" · "),
                    )
                }
            },
        ) {
            val shown = book
            if (shown != null) body(shown)
            else if (failed) item(key = "book_error") {
                `in`.melo.presentation.brutal.BrutalStateView(
                    MeloIcons.LibraryMusic, stringResource(R.string.audiobooks_error_title), message = stringResource(R.string.audiobooks_book_error_body),
                    action = stringResource(R.string.podcasts_retry), onAction = { retry += 1 },
                )
            } else item(key = "book_loading") { `in`.melo.presentation.brutal.BrutalRowSkeleton(6) }
        }
        return
    }
    if (google) {
        val listState = androidx.compose.foundation.lazy.rememberLazyListState()
        val settings by model.ui.settings.collectAsStateWithLifecycle()
        val dark = `in`.melo.ui.theme.LocalMeloDarkTheme.current
        val palette = rememberPagePalette(book?.coverUrl.takeIf { settings.detailPageTint }, dark)
        MaterialTheme(colorScheme = pageScheme(palette, settings.detailPageTint, dark)) {
            `in`.melo.presentation.material.GoogleDetailPage(
                title = book?.title ?: stringResource(R.string.audiobooks_title),
                listState = listState,
                onBack = { navController.navigateUp() },
                bottomPadding = MiniPlayerHeight + 24.dp,
                header = {
                    book?.let { shown ->
                        `in`.melo.presentation.material.GoogleCoverHeader(
                            shown.coverUrl, shown.title, shown.author,
                            listOf(
                                pluralStringResource(R.plurals.audiobooks_chapter_count, shown.chapters.size, shown.chapters.size),
                                runtimeLabel(shown.runtime), languageName(shown.language),
                            ).filter(String::isNotBlank).joinToString(" · "),
                        )
                    }
                },
            ) {
                val shown = book
                if (shown != null) body(shown)
                else if (failed) item(key = "book_error") {
                    ListeningStatusCard(
                        title = stringResource(R.string.audiobooks_error_title),
                        message = stringResource(R.string.audiobooks_book_error_body),
                        action = stringResource(R.string.podcasts_retry),
                        onAction = { retry += 1 },
                    )
                } else item(key = "book_loading") { `in`.melo.presentation.material.GoogleRowSkeleton(6) }
            }
        }
        return
    }
    `in`.melo.presentation.components.MeloPageScaffold(
        topBar = {
            MeloTopBar(
                title = { Text(book?.title ?: stringResource(R.string.audiobooks_title), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    `in`.melo.presentation.components.MeloIconButton(icon = MeloIcons.ArrowBack, contentDescription = stringResource(R.string.podcasts_back), onClick = { navController.navigateUp() })
                },
            )
        },
    ) { innerPadding ->
        val listState = androidx.compose.foundation.lazy.rememberLazyListState()
        Box(Modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = MeloLayout.PageGutter,
                    end = MeloLayout.PageGutter,
                    top = innerPadding.calculateTopPadding() + 12.dp,
                    bottom = 38.dp + MiniPlayerHeight,
                ),
                verticalArrangement = Arrangement.spacedBy(MeloLayout.Space3),
            ) {
                val shown = book
                if (shown == null) {
                    if (loading) item(key = "book_loading") { ListeningShelfPlaceholder(label = stringResource(R.string.audiobooks_loading_book)) }
                    else if (failed) item(key = "book_error") {
                        ListeningStatusCard(
                            title = stringResource(R.string.audiobooks_error_title),
                            message = stringResource(R.string.audiobooks_book_error_body),
                            action = stringResource(R.string.podcasts_retry),
                            onAction = { retry += 1 },
                        )
                    }
                    return@LazyColumn
                }
                item(key = "book_header") {
                    Row(horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space4), verticalAlignment = Alignment.CenterVertically) {
                        SmartImage(
                            model = shown.coverUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            shape = MeloLayout.ArtworkShape,
                            modifier = Modifier.size(128.dp).artworkOutline(MeloLayout.ArtworkShape),
                        )
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(MeloLayout.Space1)) {
                            Text(shown.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            if (shown.author.isNotBlank()) Text(shown.author, style = MaterialTheme.typography.bodyMedium)
                            val facts = listOf(
                                pluralStringResource(R.plurals.audiobooks_chapter_count, shown.chapters.size, shown.chapters.size),
                                runtimeLabel(shown.runtime),
                                languageName(shown.language),
                            ).filter(String::isNotBlank).joinToString(" · ")
                            Text(facts, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                body(shown)
            }
            ListScrollBar(listState, top = innerPadding.calculateTopPadding(), bottom = MiniPlayerHeight)
        }
    }
}

@Composable
private fun ChapterRow(number: Int, title: String, duration: String, current: Boolean, onClick: () -> Unit) {
    if (`in`.melo.ui.theme.isBrutalDesign()) {
        `in`.melo.presentation.brutal.BrutalChapterRow(number, title, duration, current, onClick)
        return
    }
    if (`in`.melo.ui.theme.isMaterialDesign()) {
        `in`.melo.presentation.material.GoogleRow(active = current, onClick = onClick) {
            Text(number.toString(), Modifier.width(28.dp), style = MaterialTheme.typography.labelLarge, color = `in`.melo.presentation.material.googleSupportingColor(current))
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (duration.isNotEmpty()) Text(duration, style = MaterialTheme.typography.bodyMedium, color = `in`.melo.presentation.material.googleSupportingColor(current))
        }
        return
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "$number. $title, $duration"; role = Role.Button },
        shape = MeloLayout.CardShape,
        color = if (current) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
        else `in`.melo.presentation.components.pageCardColor(MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Row(
            Modifier.padding(horizontal = MeloLayout.Space3, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space3),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                number.toString(),
                modifier = Modifier.width(28.dp),
                style = MaterialTheme.typography.labelLarge,
                color = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                title,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (duration.isNotEmpty()) {
                Text(duration, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Plays the whole book in reading order from [index], [positionMs] into that chapter, and remembers it. */
private fun playBook(context: Context, model: MeloModel, book: Audiobook, index: Int, positionMs: Long) {
    val chapter = book.chapters.getOrNull(index) ?: return
    // Chapters belong in reading order, so a shuffled queue is put back first.
    if (model.player.state.value.shuffle) model.player.shuffle()
    AudiobookProgress.start(context, book.summary, chapter.fileName, positionMs)
    model.play(book.tracks(), index, positionMs)
}

/** `13:06:44` from the catalogue reads as `13 h 6 min`. */
@Composable
private fun runtimeLabel(runtime: String): String {
    val parts = runtime.split(':').mapNotNull { it.trim().toIntOrNull() }
    if (parts.isEmpty() || parts.size != runtime.split(':').size) return ""
    val minutes = when (parts.size) {
        3 -> parts[0] * 60 + parts[1]
        2 -> parts[0]
        else -> return ""
    }
    if (minutes <= 0) return ""
    val hours = minutes / 60
    return if (hours > 0) stringResource(R.string.audiobooks_runtime_hours, hours, minutes % 60)
    else stringResource(R.string.audiobooks_runtime_minutes, minutes)
}

private fun clock(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

/** "eng" or "en" as the language's name in the phone's language; anything unrecognised is shown as given. */
internal fun languageName(code: String): String {
    val tag = code.trim()
    if (tag.isEmpty() || !tag.all(Char::isLetter) || tag.length !in 2..3) return tag
    val name = java.util.Locale.forLanguageTag(tag.lowercase()).getDisplayLanguage(java.util.Locale.getDefault())
    return if (name.isBlank() || name.equals(tag, ignoreCase = true)) tag
    else name.replaceFirstChar { it.titlecase(java.util.Locale.getDefault()) }
}
