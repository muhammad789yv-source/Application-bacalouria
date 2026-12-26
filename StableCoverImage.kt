package com.example.ui.components

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest

/**
 * كاش أغلفة ثابت في الذاكرة.
 *
 * الغلاف المضغوط (base64) كان بيتفكّ من جديد مع كل إعادة بناء للقايمة، والقايمة
 * بتتبني من جديد مع كل تحديث من Firestore — فالنتيجة كانت «فلاشة»: الصورة تظهر
 * وتختفي وتظهر. هنا بنفكّها مرة واحدة ونحتفظ بالنتيجة بمفتاح ثابت لكل كورس.
 */
object CoverBitmapCache {

    private const val MAX_ENTRIES = 24

    private val cache = object : LinkedHashMap<String, ImageBitmap>(MAX_ENTRIES, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>?): Boolean =
            size > MAX_ENTRIES
    }

    fun key(id: String, data: String): String = "$id:${data.length}:${data.hashCode()}"

    @Synchronized
    fun get(key: String): ImageBitmap? = cache[key]

    @Synchronized
    fun put(key: String, value: ImageBitmap) {
        cache[key] = value
    }
}

/**
 * غلاف مستقر: مفتاح كاش ثابت، فك مرة واحدة للصور المضغوطة، وطلب صورة واحد
 * للروابط مع memoryCacheKey ثابت ومن غير crossfade (الـcrossfade هو اللي بيعمل
 * الفلاشة مع كل recomposition).
 */
@Composable
fun StableCoverImage(
    coverKey: String,
    coverUrl: String,
    coverData: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    fallback: (@Composable () -> Unit)? = null,
) {
    val context = LocalContext.current
    val bitmap = if (coverData.isNotBlank()) {
        val cacheKey = CoverBitmapCache.key(coverKey, coverData)
        remember(cacheKey) {
            CoverBitmapCache.get(cacheKey) ?: runCatching {
                val bytes = Base64.decode(coverData, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }.getOrNull()?.also { CoverBitmapCache.put(cacheKey, it) }
        }
    } else {
        null
    }

    when {
        bitmap != null -> Image(
            bitmap = bitmap,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier,
        )
        coverUrl.isNotBlank() -> AsyncImage(
            model = ImageRequest.Builder(context)
                .data(coverUrl)
                .memoryCacheKey(coverUrl)
                .diskCacheKey(coverUrl)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .crossfade(false)
                .build(),
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier,
        )
        else -> Box(modifier = modifier, contentAlignment = Alignment.Center) {
            fallback?.invoke()
        }
    }
}
