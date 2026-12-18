package com.bhavyakorat.ingrediento.ui.components

/*
 * IngredientIcons: our own emoji-style picture for every built-in ingredient.
 *
 * ONE RULE: the file name is the ingredient's id from recipes.json.
 *     app/src/main/assets/pictures/ingredients/okra.webp   ->   the icon of "okra"
 * Put a file there (.webp or .png, square, see-through background, 192 x 192 is enough) and the
 * app shows it everywhere. No file, e.g. for an ingredient you made yourself in the app? Then you
 * see its emoji, or its first letter. Nothing to change in recipes.json or in the code.
 *
 * Where they come from: Microsoft's Fluent Emoji (free, MIT licence, the licence text is in
 * assets/pictures/) and drawings made for this app in the same style. The drawing script is in
 * android/design/ingredient-icons/.
 *
 * Why not simply painterResource? A picture file must be unpacked ("decoded") before it can be
 * drawn. We do that on a background thread and remember the result, so scrolling stays smooth.
 */

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import com.bhavyakorat.ingrediento.ui.theme.Motion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object IngredientIcons {
    const val FOLDER = "pictures/ingredients"

    /** ingredient id -> file path. Read from the app's assets once, then remembered. */
    private var files: Map<String, String>? = null

    /** The icon file of this ingredient, or null when there is none. */
    @Synchronized
    fun find(context: Context, ingredientId: String): String? {
        val all = files ?: context.assets.list(FOLDER).orEmpty()
            .associate { it.substringBeforeLast('.') to "$FOLDER/$it" }
            .also { files = it }
        return all[ingredientId]
    }

    /** Icons that are already unpacked. All 156 together need about 23 MB, so they all fit. */
    private val ready = object : LruCache<String, ImageBitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.asAndroidBitmap().allocationByteCount
    }

    internal fun cached(path: String): ImageBitmap? = ready.get(path)

    internal suspend fun load(context: Context, path: String): ImageBitmap? =
        cached(path) ?: withContext(Dispatchers.IO) {
            // A broken file must never crash the app: then there is simply no picture.
            runCatching { context.assets.open(path).use(BitmapFactory::decodeStream)?.asImageBitmap() }
                .getOrNull()
                ?.also { ready.put(path, it) }
        }
}

/** The icon file of an ingredient, or null (then draw its emoji or first letter). */
@Composable
fun rememberIngredientIcon(ingredientId: String): String? {
    val context = LocalContext.current
    return remember(ingredientId) { IngredientIcons.find(context, ingredientId) }
}

/** Draws one icon. decorative(): the name is always written next to it, so TalkBack skips it. */
@Composable
fun IngredientIcon(path: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var icon by remember(path) { mutableStateOf(IngredientIcons.cached(path)) }
    // Already in memory = there at once. The very first time it fades in softly.
    val shown = remember(path) { Animatable(if (icon != null) 1f else 0f) }
    val fade = Motion.fadeQuick<Float>()
    LaunchedEffect(path) {
        if (icon == null) icon = IngredientIcons.load(context, path)
        shown.animateTo(1f, fade)
    }
    Box(modifier.decorative()) {
        icon?.let {
            Image(
                bitmap = it,
                contentDescription = null,
                filterQuality = FilterQuality.Medium, // stays crisp when drawn small
                modifier = Modifier.fillMaxSize().graphicsLayer { alpha = shown.value },
            )
        }
    }
}
