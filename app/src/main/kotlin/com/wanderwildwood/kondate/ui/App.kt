package com.wanderwildwood.kondate.ui

import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wanderwildwood.kondate.R
import com.wanderwildwood.kondate.data.Recipe
import com.wanderwildwood.kondate.data.Store
import com.wanderwildwood.kondate.importer.JsonLd
import com.wanderwildwood.kondate.importer.PastedRecipe
import com.wanderwildwood.kondate.importer.Reader
import com.wanderwildwood.kondate.sync.Cloud
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What another app handed this one: a page to read, or some text. */
sealed interface Incoming {
    data class Link(val url: String) : Incoming
    data class Text(val subject: String, val text: String) : Incoming
}

/** The places in the app. Each opens over the one it was reached from, and Back closes it. */
sealed interface Screen {
    data object List : Screen
    data class Recipe(val id: String) : Screen
    /** A recipe being typed in or changed: [id] null for a new one, [draft] what it starts from. */
    data class Edit(val id: String?, val draft: com.wanderwildwood.kondate.data.Recipe? = null, val note: Int = 0) : Screen
    data class Cook(val id: String) : Screen
    data class Reading(val url: String) : Screen
    /** Recipe text pasted in, to be sorted into a draft. */
    data object Paste : Screen
    data object Settings : Screen
    data object Nextcloud : Screen
}

@Composable
fun RecipesApp(incoming: Incoming?, onTaken: () -> Unit) {
    val context = LocalContext.current
    val store = remember { Store.get(context) }
    // Kept through the process being stopped, so a recipe half typed in is not lost.
    var stack by rememberSaveable(stateSaver = ScreenStack.saver) { mutableStateOf(listOf<Screen>(Screen.List)) }
    var about by remember { mutableStateOf(false) }
    // What each place holds, kept apart for each place in the stack, so an editor opened over
    // another starts empty. Text being typed in is kept under what opens over it, for Back to
    // find as it was; any other place starts afresh each time it is come back to, as it always has.
    val held = rememberSaveableStateHolder()
    // The list's search, kept here so it is still open on Back from a recipe found with it.
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    fun endSearch() { searching = false; query = "" }
    // Leaving the app from the list ends the search. Leaving from a recipe keeps it for the way back.
    val activity = LocalActivity.current
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (activity?.isChangingConfigurations != true && stack.last() == Screen.List) endSearch()
    }

    fun move(next: List<Screen>) {
        val stays = next.mapIndexedNotNull { at, s -> ScreenStack.key(at, s).takeIf { at == next.lastIndex || ScreenStack.typing(s) } }.toSet()
        stack.forEachIndexed { at, s -> ScreenStack.key(at, s).let { if (it !in stays) held.removeState(it) } }
        stack = next
    }
    fun go(s: Screen) { move(stack + s) }
    fun back() { if (stack.size > 1) move(stack.dropLast(1)) }
    fun replace(s: Screen) { move(stack.dropLast(1) + s) }

    /** The page at [url] read, or its recipe when it is here already. */
    fun placeFor(url: String): Screen {
        val known = store.byUrl(url) ?: return Screen.Reading(url)
        FootNotice.say(context, context.getString(R.string.already_saved))
        return Screen.Recipe(known.id)
    }
    fun draftOf(text: String) = Screen.Edit(null, draftFromText("", text), R.string.paste_draft_note)

    LaunchedEffect(incoming) {
        val i = incoming ?: return@LaunchedEffect
        val next = when (i) {
            is Incoming.Link -> placeFor(i.url)
            // Shared words (not just a link): sorted into a draft, on the phone.
            is Incoming.Text -> Screen.Edit(null, draftFromText(i.subject, i.text), R.string.paste_draft_note)
        }
        endSearch()
        move(ScreenStack.opening(stack, next))
        // Taken last, so the same share is not handled again; taking it ends this effect.
        onTaken()
    }

    BackHandler(enabled = stack.size > 1) { back() }
    val cloud = remember { Cloud.get(context) }
    val account by cloud.account.collectAsStateWithLifecycle()

    val top = stack.last()
    held.SaveableStateProvider(ScreenStack.key(stack.size - 1, top)) { when (val s = top) {
        Screen.List -> ListScreen(
            store = store,
            searching = searching,
            query = query,
            onSearching = { searching = it; if (!it) query = "" },
            onQuery = { query = it },
            onOpen = { go(Screen.Recipe(it)) },
            onNew = { endSearch(); go(Screen.Edit(null)) },
            // What was copied goes straight to its draft, or its page; the box opens when there is neither.
            onPaste = {
                endSearch()
                when (val c = Copied.from(context)) {
                    is Copied.Link -> go(placeFor(c.url))
                    is Copied.Recipe -> go(draftOf(c.text))
                    else -> go(Screen.Paste)
                }
            },
            onLink = { url -> endSearch(); go(placeFor(url)) },
            onSettings = { endSearch(); go(Screen.Settings) },
            onPull = if (account != null) ({ cloud.syncAndWait() }) else null,
        )
        is Screen.Recipe -> RecipeScreen(
            store = store,
            id = s.id,
            onBack = ::back,
            onEdit = { go(Screen.Edit(s.id)) },
            onCook = { go(Screen.Cook(s.id)) },
        )
        is Screen.Edit -> EditScreen(
            store = store,
            id = s.id,
            draft = s.draft,
            note = s.note,
            // A new recipe, or an edit kept as a copy beside a sync's version, opens on its own page.
            onDone = { saved -> if (saved != null && saved != s.id) replace(Screen.Recipe(saved)) else back() },
        )
        is Screen.Cook -> CookScreen(store = store, id = s.id, onBack = ::back)
        is Screen.Reading -> ReadingScreen(
            store = store,
            url = s.url,
            onSaved = { replace(Screen.Recipe(it)) },
            onTypeIn = { draft, note -> replace(Screen.Edit(null, draft, note)) },
            // Here the page has just refused, so an address still on the clipboard is not read again.
            onPaste = {
                val c = Copied.from(context)
                replace(if (c is Copied.Recipe) draftOf(c.text) else Screen.Paste)
            },
            onBack = ::back,
        )
        Screen.Paste -> PasteScreen(
            onDraft = { text -> replace((Copied.of(text) as? Copied.Link)?.let { placeFor(it.url) } ?: draftOf(text)) },
            onBack = ::back,
        )
        Screen.Settings -> SettingsScreen(
            store = store,
            onBack = ::back,
            onAbout = { about = true },
            onOpen = { move(listOf(Screen.List, Screen.Recipe(it))) },
            onNextcloud = { go(Screen.Nextcloud) },
        )
        Screen.Nextcloud -> NextcloudScreen(cloud = Cloud.get(context), onBack = ::back)
    } }
    if (about) AboutDialog(onDismiss = { about = false })
}

/**
 * Recipes from a file the reader picked in Settings: brought in, said so, and
 * the id of the one recipe when there was only one, to open it.
 */
suspend fun bringIn(context: Context, store: Store, uri: Uri): String? {
    val recipes = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
        }.getOrNull()?.let { JsonLd.recipesAndTicksInJson(it) }.orEmpty()
    }
    if (recipes.isEmpty()) {
        FootNotice.say(context, context.getString(R.string.import_none))
        return null
    }
    val before = store.all.value.map { it.id }.toSet()
    val count = withContext(Dispatchers.IO) { store.bringIn(recipes) }
    if (count < recipes.size) {
        // The phone's storage would not take them all: said, with how many did come in.
        FootNotice.say(context, context.getString(R.string.import_stopped, count, recipes.size))
        return null
    }
    FootNotice.say(context, context.resources.getQuantityString(R.plurals.imported, count, count))
    if (recipes.size != 1) return null
    return recipes[0].first.id.takeIf { it.isNotEmpty() && store.get(it) != null }
        ?: store.all.value.map { it.id }.firstOrNull { it !in before }
}

/** Reading a page shared here; it gives way to the recipe, or to the form to type it in. */
@Composable
private fun ReadingScreen(
    store: Store,
    url: String,
    onSaved: (String) -> Unit,
    onTypeIn: (Recipe, Int) -> Unit,
    onPaste: () -> Unit,
    onBack: () -> Unit,
) {
    var failed by remember(url) { mutableStateOf<Int?>(null) }
    var attempt by remember(url) { mutableStateOf(0) }
    LaunchedEffect(url, attempt) {
        failed = null
        when (val r = withContext(Dispatchers.IO) { Reader.read(url) }) {
            is Reader.Result.Found -> {
                val kept = try {
                    withContext(Dispatchers.IO) { store.save(r.recipe.copy(id = "")) }
                } catch (_: java.io.IOException) {
                    null
                }
                // The phone's storage would not take it: it opens in the editor, saved there or not
                // as the reader chooses, so what was read is not lost.
                if (kept != null) onSaved(kept.id) else onTypeIn(r.recipe.copy(id = ""), R.string.recipe_not_saved)
            }
            is Reader.Result.NoRecipe -> onTypeIn(Recipe(id = "", name = r.title, url = url), R.string.no_recipe_on_page)
            is Reader.Result.Failed -> failed = r.code
        }
    }
    ReadingPage(url = url, failed = failed, onRetry = { attempt++ }, onTypeIn = { onTypeIn(Recipe(id = "", name = "", url = url), 0) }, onPaste = onPaste, onBack = onBack)
}

/**
 * The draft for text that arrived by sharing or pasting. A subject the sharing app gave (a page
 * title, say) is the name only when the text itself has no first line to be one.
 */
fun draftFromText(subject: String, text: String): Recipe {
    val r = PastedRecipe.parse(text)
    return if (r.name.isBlank()) r.copy(name = subject.trim()) else r
}
