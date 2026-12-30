package io.github.akrishna87.dictionary.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.LibraryAdd
import androidx.compose.material.icons.filled.LocalLibrary
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import io.github.akrishna87.dictionary.Definition
import io.github.akrishna87.dictionary.Detail
import io.github.akrishna87.dictionary.DictionaryViewModel
import io.github.akrishna87.dictionary.LibraryPage
import io.github.akrishna87.dictionary.Source
import io.github.akrishna87.dictionary.WordEntry
import java.util.Locale

@Composable
fun DictionaryApp(vm: DictionaryViewModel) {
    var tab by rememberSaveable { mutableIntStateOf(0) } // kept when the phone is rotated
    val detail = vm.detail

    BackHandler(enabled = detail != null) { vm.close() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            // The reader takes the whole screen.
            val reading = tab == 1 && vm.libraryPage is LibraryPage.Reader
            if (detail == null && !reading) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    NavigationBarItem(
                        selected = tab == 0, onClick = { tab = 0 },
                        icon = { Icon(Icons.Default.Search, null) }, label = { Text("Search") },
                    )
                    NavigationBarItem(
                        selected = tab == 1, onClick = { tab = 1 },
                        icon = { Icon(Icons.Default.LocalLibrary, null) }, label = { Text("Library") },
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when {
                vm.unavailable -> Unavailable(onRetry = vm::retry)
                detail != null -> DetailScreen(vm, detail)
                tab == 0 -> SearchScreen(vm)
                else -> LibraryScreen(vm)
            }
        }
    }
}

@Composable
private fun Unavailable(onRetry: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("The dictionary couldn't be opened", style = MaterialTheme.typography.titleLarge)
        Text(
            "It needs about 110 MB of free space on the phone. Free some up, then try again.",
            Modifier.padding(vertical = 12.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = onRetry) { Text("Try again") }
    }
}

@Composable
private fun SearchScreen(vm: DictionaryViewModel) {
    val context = LocalContext.current
    val speech = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val heard = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS).orEmpty()
            vm.openSpoken(heard)
        }
    }

    /** Hands over to the phone's own speech recogniser, so this app needs no microphone permission. */
    fun listen() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
            .putExtra(RecognizerIntent.EXTRA_PROMPT, "Say a word")
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        try {
            speech.launch(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(context, "This phone has no speech recogniser installed", Toast.LENGTH_LONG).show()
        }
    }

    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = vm.query,
            onValueChange = vm::onQueryChange,
            modifier = Modifier.fillMaxWidth().padding(16.dp, 16.dp, 16.dp, 8.dp),
            placeholder = { Text("Search the dictionary") },
            leadingIcon = { Icon(Icons.Default.Search, null) },
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (vm.query.isNotEmpty()) {
                        IconButton(onClick = { vm.onQueryChange("") }) { Icon(Icons.Default.Close, "Clear") }
                    }
                    IconButton(onClick = ::listen) { Icon(Icons.Default.Mic, "Search by voice") }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { vm.submit() }),
        )
        if (vm.query.isBlank()) {
            Home(vm)
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
                items(vm.suggestions, key = { it.word }) { s ->
                    WordRow(s.word, onClick = { vm.open(s.word) })
                }
                if (vm.suggestions.isEmpty()) {
                    item {
                        Text(
                            "No word starts with “${vm.query.trim()}”. Press search to look for close spellings.",
                            Modifier.padding(24.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Home(vm: DictionaryViewModel) {
    LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
        vm.wordOfTheDay?.let { word ->
            item {
                Surface(
                    onClick = { vm.open(word) },
                    modifier = Modifier.fillMaxWidth().padding(16.dp, 8.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Column(Modifier.padding(20.dp)) {
                        Text("WORD OF THE DAY", style = MaterialTheme.typography.labelSmall, color = Palette.Coral)
                        Spacer(Modifier.height(6.dp))
                        Text(word, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
        item {
            TextButton(onClick = vm::openRandom, Modifier.padding(horizontal = 8.dp)) {
                Icon(Icons.Default.Shuffle, null)
                Spacer(Modifier.padding(4.dp))
                Text("Random word")
            }
        }
        if (vm.history.isNotEmpty()) {
            item { SectionHeader("Recent", action = "Clear", onAction = vm::clearHistory) }
            items(vm.history.take(15), key = { "h$it" }) { w ->
                WordRow(w, icon = Icons.Default.History, onClick = { vm.open(w) })
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, action: String? = null, onAction: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(20.dp, 12.dp, 8.dp, 0.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        if (action != null) TextButton(onClick = onAction) { Text(action) }
    }
}

@Composable
internal fun WordRow(word: String, icon: ImageVector? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.padding(6.dp))
        }
        Text(word, style = MaterialTheme.typography.titleMedium)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun DetailScreen(vm: DictionaryViewModel, detail: Detail) {
    val speaker = rememberSpeaker()
    // Nothing is read unless asked, and reading stops when the user moves to another word.
    val shownWord = (detail as? Detail.Found)?.entry?.word
    DisposableEffect(shownWord) { onDispose { speaker.stop() } }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = vm::close) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            Spacer(Modifier.weight(1f))
            if (detail is Detail.Found) {
                val entry = detail.entry
                val context = LocalContext.current
                IconButton(onClick = { speaker.say(entry.word) }) { Icon(Icons.Default.VolumeUp, "Pronounce") }
                var choosing by remember(entry.word) { mutableStateOf(false) }
                if (speaker.speaking) {
                    IconButton(onClick = speaker::stop) { Icon(Icons.Default.Stop, "Stop reading") }
                } else {
                    IconButton(onClick = { choosing = true }) { Icon(Icons.Default.RecordVoiceOver, "Read aloud") }
                }
                if (choosing) {
                    ReadAloudDialog(
                        onRead = { parts ->
                            choosing = false
                            val shown = entry.definitions.filter { it.source !in vm.hiddenSources }
                            speaker.say(readAloudScript(entry, shown, vm.notes[entry.word.lowercase()] ?: "", parts))
                        },
                        onDismiss = { choosing = false },
                    )
                }
                IconButton(onClick = { share(context, entry) }) { Icon(Icons.Default.Share, "Share") }
                var picking by remember(entry.word) { mutableStateOf(false) }
                IconButton(onClick = { picking = true }) { Icon(Icons.Default.LibraryAdd, "Add to a shelf") }
                if (picking) ShelfPickerDialog(vm, entry.word, onDone = { picking = false })
                val saved = vm.isSaved(entry.word)
                IconButton(onClick = { vm.toggleSaved(entry.word) }) {
                    Icon(
                        if (saved) Icons.Default.Star else Icons.Default.StarBorder,
                        if (saved) "Remove from saved" else "Save",
                        tint = if (saved) Palette.Coral else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
        when (detail) {
            Detail.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            is Detail.Missing -> Missing(vm, detail)
            is Detail.Found -> Entry(vm, detail.entry, speaker)
        }
    }
}

@Composable
private fun Missing(vm: DictionaryViewModel, detail: Detail.Missing) {
    LazyColumn(contentPadding = PaddingValues(20.dp)) {
        item {
            Text("“${detail.word}” isn't in the dictionary.", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(12.dp))
            if (detail.similar.isNotEmpty()) Text("Did you mean", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(detail.similar, key = { it }) { w -> WordRow(w, onClick = { vm.open(w) }) }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun Entry(vm: DictionaryViewModel, entry: WordEntry, speaker: Speaker) {
    val present = Source.entries.filter { s -> entry.definitions.any { it.source == s } }
    val shown = entry.definitions.filter { it.source !in vm.hiddenSources }
    var thesaurus by remember(entry.word) { mutableStateOf(false) }
    LazyColumn(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)) {
        item {
            Text(entry.word, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Black)
            entry.pronunciation?.let {
                Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.titleMedium)
            }
            val partsOfSpeech = entry.definitions.map { it.partOfSpeech }.filter { it.isNotEmpty() }.distinct()
            if (partsOfSpeech.isNotEmpty()) {
                Text(
                    partsOfSpeech.joinToString(" · "),
                    style = MaterialTheme.typography.titleSmall,
                    fontStyle = FontStyle.Italic,
                    color = Palette.Coral,
                )
            }
            entry.redirectedFrom?.let {
                Text("Showing the base form of “$it”", color = Palette.Coral, style = MaterialTheme.typography.bodyMedium)
            }
            OutlinedTextField(
                value = vm.notes[entry.word.lowercase()] ?: "",
                onValueChange = { vm.setNote(entry.word, it) },
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                label = { Text("My note") },
                placeholder = { Text("Where you met it, a memory trick…") },
                shape = RoundedCornerShape(16.dp),
            )
            Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !thesaurus, onClick = { thesaurus = false }, label = { Text("Definitions") })
                FilterChip(selected = thesaurus, onClick = { thesaurus = true }, label = { Text("Thesaurus") })
            }
            if (present.size > 1 && !thesaurus) {
                FlowRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    present.forEach { s ->
                        FilterChip(
                            selected = s !in vm.hiddenSources,
                            onClick = { vm.toggleSource(s) },
                            label = { Text(s.label) },
                        )
                    }
                }
            }
        }
        if (thesaurus) {
            thesaurusItems(vm, entry)
            return@LazyColumn
        }
        if (shown.isEmpty()) {
            item { Text("All sources are hidden.", Modifier.padding(top = 24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        shown.groupBy { it.source }.forEach { (source, defs) ->
            item(key = "src-${source.code}") {
                Column(Modifier.padding(top = 24.dp)) {
                    Text(source.label.uppercase(Locale.ROOT), style = MaterialTheme.typography.labelSmall, color = Palette.Violet)
                    Text(source.blurb, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            var lastPos: String? = null
            defs.forEachIndexed { i, d ->
                if (d.partOfSpeech.isNotEmpty() && d.partOfSpeech != lastPos) {
                    item(key = "pos-${source.code}-$i") {
                        Text(
                            d.partOfSpeech,
                            Modifier.padding(top = 16.dp),
                            style = MaterialTheme.typography.titleMedium,
                            fontStyle = FontStyle.Italic,
                            color = Palette.Coral,
                        )
                    }
                }
                lastPos = d.partOfSpeech
                item(key = "def-${source.code}-$i") { DefinitionRow(vm, i + 1, d, speaker) }
            }
        }
        item { Spacer(Modifier.height(32.dp)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DefinitionRow(vm: DictionaryViewModel, number: Int, d: Definition, speaker: Speaker) {
    val context = LocalContext.current
    Row(Modifier.padding(top = 10.dp)) {
        Text("$number.", Modifier.width(28.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.weight(1f)) {
            Text(d.text, style = MaterialTheme.typography.bodyLarge)
            if (d.example.isNotEmpty()) {
                Text(
                    "“${d.example}”",
                    Modifier.padding(top = 4.dp),
                    fontStyle = FontStyle.Italic,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            WordChips(vm, "Synonyms", d.synonyms)
            WordChips(vm, "Antonyms", d.antonyms)
        }
        // Reads just this definition, plus whichever of its example, synonyms and antonyms
        // the user last ticked in the Read aloud dialog.
        IconButton(onClick = {
            val parts = ReadAloudChoices(context).load() + ReadPart.Definitions
            speaker.say(definitionScript(d, parts))
        }) {
            Icon(Icons.Default.VolumeUp, "Read this definition", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** The Thesaurus tab: every synonym and antonym of the word, then the related words of each sense. */
private fun androidx.compose.foundation.lazy.LazyListScope.thesaurusItems(vm: DictionaryViewModel, entry: WordEntry) {
    val synonyms = entry.allSynonyms
    val antonyms = entry.allAntonyms
    val senses = entry.definitions.filter {
        it.synonyms.isNotEmpty() || it.antonyms.isNotEmpty() || it.similar.isNotEmpty() ||
            it.broader.isNotEmpty() || it.narrower.isNotEmpty()
    }
    if (synonyms.isEmpty() && antonyms.isEmpty() && senses.isEmpty()) {
        item {
            Text(
                "No synonyms or antonyms are recorded for this word.",
                Modifier.padding(top = 24.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }
    item(key = "th-all") {
        Column(Modifier.padding(top = 20.dp)) {
            WordChips(vm, "All synonyms", synonyms.take(40), big = true)
            WordChips(vm, "All antonyms", antonyms.take(40), big = true)
        }
    }
    items(senses.size, key = { "th-$it" }) { i ->
        val d = senses[i]
        Column(Modifier.padding(top = 20.dp)) {
            Text(
                listOf(d.partOfSpeech, d.source.label).filter { it.isNotEmpty() }.joinToString(" · ").uppercase(Locale.ROOT),
                style = MaterialTheme.typography.labelSmall,
                color = Palette.Violet,
            )
            Text(d.text, Modifier.padding(top = 2.dp), style = MaterialTheme.typography.bodyMedium)
            WordChips(vm, "Synonyms", d.synonyms)
            WordChips(vm, "Antonyms", d.antonyms)
            WordChips(vm, "Similar", d.similar)
            WordChips(vm, "Broader", d.broader)
            WordChips(vm, "Narrower", d.narrower)
        }
    }
}

/** A labelled row of tappable words; draws nothing when the list is empty. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WordChips(vm: DictionaryViewModel, label: String, words: List<String>, big: Boolean = false) {
    if (words.isEmpty()) return
    Text(
        label,
        Modifier.padding(top = if (big) 16.dp else 8.dp),
        style = if (big) MaterialTheme.typography.titleSmall else MaterialTheme.typography.labelMedium,
        color = if (label.contains("Antonym")) Palette.Coral else MaterialTheme.colorScheme.onSurfaceVariant,
    )
    FlowRow(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        words.forEach { w -> AssistChip(onClick = { vm.open(w) }, label = { Text(w) }) }
    }
}

private fun share(context: Context, entry: WordEntry) {
    val first = entry.definitions.firstOrNull()
    val text = buildString {
        append(entry.word)
        if (first != null) append(": ").append(first.text)
    }
    context.startActivity(
        Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null),
    )
}
