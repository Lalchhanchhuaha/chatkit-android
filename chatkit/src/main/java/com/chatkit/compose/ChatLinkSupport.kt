package com.chatkit.compose

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import android.util.Patterns
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.regex.Pattern

internal data class DetectedLink(
    val start: Int,
    val end: Int,
    val url: String,
)

internal data class LinkPreviewMetadata(
    val url: String,
    val title: String?,
    val imageUrl: String?,
)

/**
 * WhatsApp/iOS-style URL detection, bubble styling, and disk-cached link previews.
 */
internal object ChatLinkSupport {
    private val trailingPunctuation = charArrayOf('.', ',', ';', ':', '!', '?', ')', ']', '}', '"', '\'')

    fun firstUrl(text: String): String? = detectedLinks(text).firstOrNull()?.url

    fun detectedLinks(text: String): List<DetectedLink> {
        if (text.isBlank()) return emptyList()
        val matcher = Patterns.WEB_URL.matcher(text)
        val results = mutableListOf<DetectedLink>()
        while (matcher.find()) {
            val start = matcher.start()
            var end = matcher.end()
            // Avoid matching email local@domain as a web URL.
            if (start > 0 && text[start - 1] == '@') continue
            while (end > start && text[end - 1] in trailingPunctuation) {
                val ch = text[end - 1]
                if (ch == ')' && text.substring(start, end).count { it == '(' } >=
                    text.substring(start, end).count { it == ')' }
                ) {
                    break
                }
                end--
            }
            if (end <= start) continue
            val raw = text.substring(start, end)
            val normalized = normalizeUrl(raw) ?: continue
            results += DetectedLink(start = start, end = end, url = normalized)
        }
        return results
    }

    fun normalizeUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val withScheme = if (
            trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }
        return runCatching {
            val uri = URI(withScheme)
            if (uri.host.isNullOrBlank()) null else withScheme
        }.getOrNull()
    }

    /** Hostname shown under the preview title (WhatsApp/iOS-style). */
    fun displayHost(url: String): String {
        val host = runCatching { URI(url).host?.lowercase(Locale.US) }.getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: url
        return if (host.startsWith("www.")) host.removePrefix("www.") else host
    }

    /** Underlined links — `#0900E3` in light mode, near-white `#F8F9FA` in dark mode (iOS parity). */
    fun linkColor(isDarkTheme: Boolean): Color =
        if (isDarkTheme) Color(0xFFF8F9FA) else Color(0xFF0900E3)

    fun openUrl(context: Context, url: String) {
        val normalized = normalizeUrl(url) ?: url
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(normalized)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }
}

internal data class LoadedLinkPreview(
    val metadata: LinkPreviewMetadata,
    val bitmap: Bitmap?,
)

/**
 * In-memory + disk-cached OpenGraph metadata & preview image loader.
 */
internal object ChatLinkPreviewCache {
    private val metadataMemory = LruCache<String, LinkPreviewMetadata>(120)
    private val imageMemory = LruCache<String, Bitmap>(48)
    private val inFlight = ConcurrentHashMap<String, Deferred<LoadedLinkPreview>>()

    private val metaTagRegex = Pattern.compile(
        "<meta\\s+[^>]*>",
        Pattern.CASE_INSENSITIVE or Pattern.DOTALL,
    )
    private val titleTagRegex = Pattern.compile(
        "<title[^>]*>(.*?)</title>",
        Pattern.CASE_INSENSITIVE or Pattern.DOTALL,
    )

    fun cachedPreview(url: String): LoadedLinkPreview? {
        val meta = metadataMemory.get(url) ?: return null
        return LoadedLinkPreview(metadata = meta, bitmap = imageMemory.get(url))
    }

    suspend fun load(context: Context, url: String): LoadedLinkPreview {
        cachedPreview(url)?.let { return it }
        val appContext = context.applicationContext
        return coroutineScope {
            val existing = inFlight[url]
            if (existing != null) {
                return@coroutineScope existing.await()
            }
            val deferred = async(Dispatchers.IO) {
                try {
                    loadFromDiskOrNetwork(appContext, url)
                } finally {
                    inFlight.remove(url)
                }
            }
            val prev = inFlight.putIfAbsent(url, deferred)
            (prev ?: deferred).await()
        }
    }

    private fun loadFromDiskOrNetwork(context: Context, url: String): LoadedLinkPreview {
        val cacheDir = File(context.cacheDir, "ChatKitLinkPreviews").apply { mkdirs() }
        val key = sha256Hex(url)
        val metaFile = File(cacheDir, "$key.meta")
        val imgFile = File(cacheDir, "$key.img")

        if (metaFile.exists()) {
            val cachedMeta = runCatching { readMetaFile(metaFile, url) }.getOrNull()
            if (cachedMeta != null) {
                val cachedBitmap = if (imgFile.exists()) {
                    runCatching { BitmapFactory.decodeFile(imgFile.absolutePath) }.getOrNull()
                } else {
                    null
                }
                metadataMemory.put(url, cachedMeta)
                if (cachedBitmap != null) imageMemory.put(url, cachedBitmap)
                return LoadedLinkPreview(cachedMeta, cachedBitmap)
            }
        }

        val fetchedMeta = fetchMetadata(url)
        val fetchedBitmap = fetchedMeta.imageUrl?.let { fetchImage(it, imgFile) }

        metadataMemory.put(url, fetchedMeta)
        if (fetchedBitmap != null) imageMemory.put(url, fetchedBitmap)
        runCatching { writeMetaFile(metaFile, fetchedMeta) }

        return LoadedLinkPreview(fetchedMeta, fetchedBitmap)
    }

    private fun fetchMetadata(url: String): LinkPreviewMetadata {
        return runCatching {
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 6_000
                readTimeout = 6_000
                requestMethod = "GET"
                setRequestProperty(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36",
                )
                setRequestProperty("Accept", "text/html,application/xhtml+xml")
            }
            try {
                val code = connection.responseCode
                if (code !in 200..299) {
                    return LinkPreviewMetadata(url = url, title = null, imageUrl = null)
                }
                val contentType = connection.contentType.orEmpty().lowercase(Locale.US)
                if (contentType.isNotEmpty() && !contentType.contains("html") && !contentType.contains("xml")) {
                    return LinkPreviewMetadata(url = url, title = null, imageUrl = null)
                }
                val maxBytes = 128 * 1024
                val buffer = ByteArrayOutputStream()
                connection.inputStream.use { input ->
                    val chunk = ByteArray(4096)
                    var total = 0
                    while (total < maxBytes) {
                        val read = input.read(chunk)
                        if (read <= 0) break
                        buffer.write(chunk, 0, read)
                        total += read
                    }
                }
                val html = buffer.toString(Charsets.UTF_8.name())
                val finalUrl = connection.url?.toString() ?: url
                parseHtmlMetadata(pageUrl = finalUrl, originalUrl = url, html = html)
            } finally {
                connection.disconnect()
            }
        }.getOrElse {
            LinkPreviewMetadata(url = url, title = null, imageUrl = null)
        }
    }

    private fun parseHtmlMetadata(
        pageUrl: String,
        originalUrl: String,
        html: String,
    ): LinkPreviewMetadata {
        var ogTitle: String? = null
        var twitterTitle: String? = null
        var ogImage: String? = null
        var twitterImage: String? = null

        val metaMatcher = metaTagRegex.matcher(html)
        while (metaMatcher.find()) {
            val tag = metaMatcher.group()
            val key = (extractAttr(tag, "property") ?: extractAttr(tag, "name"))
                ?.lowercase(Locale.US)
                ?: continue
            val content = extractAttr(tag, "content")?.trim()?.takeIf { it.isNotEmpty() } ?: continue
            when (key) {
                "og:title" -> if (ogTitle == null) ogTitle = decodeHtmlEntities(content)
                "twitter:title" -> if (twitterTitle == null) twitterTitle = decodeHtmlEntities(content)
                "og:image", "og:image:secure_url" -> if (ogImage == null) ogImage = resolveUrl(pageUrl, content)
                "twitter:image", "twitter:image:src" -> if (twitterImage == null) twitterImage = resolveUrl(pageUrl, content)
            }
        }

        val fallbackTitle = if (ogTitle == null && twitterTitle == null) {
            val titleMatcher = titleTagRegex.matcher(html)
            if (titleMatcher.find()) {
                decodeHtmlEntities(titleMatcher.group(1).orEmpty())
                    .replace(Regex("\\s+"), " ")
                    .trim()
                    .takeIf { it.isNotEmpty() }
            } else {
                null
            }
        } else {
            null
        }

        return LinkPreviewMetadata(
            url = originalUrl,
            title = ogTitle ?: twitterTitle ?: fallbackTitle,
            imageUrl = ogImage ?: twitterImage,
        )
    }

    private fun extractAttr(tag: String, attrName: String): String? {
        val pattern = Pattern.compile(
            """\b${Pattern.quote(attrName)}\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s>]+))""",
            Pattern.CASE_INSENSITIVE,
        )
        val m = pattern.matcher(tag)
        if (!m.find()) return null
        return m.group(1) ?: m.group(2) ?: m.group(3)
    }

    private fun resolveUrl(baseUrl: String, candidate: String): String? {
        val cleaned = decodeHtmlEntities(candidate).trim()
        if (cleaned.isEmpty()) return null
        return runCatching {
            val resolved = URI(baseUrl).resolve(cleaned).toString()
            if (resolved.startsWith("http://", true) || resolved.startsWith("https://", true)) {
                resolved
            } else {
                null
            }
        }.getOrNull()
    }

    private fun fetchImage(imageUrl: String, diskFile: File): Bitmap? {
        return runCatching {
            val connection = (URL(imageUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 6_000
                readTimeout = 6_000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36")
            }
            try {
                if (connection.responseCode !in 200..299) return null
                val maxBytes = 2 * 1024 * 1024
                val out = ByteArrayOutputStream()
                connection.inputStream.use { input ->
                    val chunk = ByteArray(8192)
                    var total = 0
                    while (total < maxBytes) {
                        val read = input.read(chunk)
                        if (read <= 0) break
                        out.write(chunk, 0, read)
                        total += read
                    }
                }
                val bytes = out.toByteArray()
                if (bytes.isEmpty()) return null
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
                var sampleSize = 1
                while (bounds.outWidth / sampleSize > 720 || bounds.outHeight / sampleSize > 720) {
                    sampleSize *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
                    ?: return null
                runCatching {
                    diskFile.outputStream().use { fos ->
                        bitmap.compress(Bitmap.CompressFormat.JPEG, 82, fos)
                    }
                }
                bitmap
            } finally {
                connection.disconnect()
            }
        }.getOrNull()
    }

    private fun writeMetaFile(file: File, meta: LinkPreviewMetadata) {
        val text = "${meta.title.orEmpty().replace('\n', ' ')}\n${meta.imageUrl.orEmpty()}"
        file.writeText(text, Charsets.UTF_8)
    }

    private fun readMetaFile(file: File, url: String): LinkPreviewMetadata {
        val lines = file.readLines(Charsets.UTF_8)
        val title = lines.getOrNull(0)?.trim()?.takeIf { it.isNotEmpty() }
        val imageUrl = lines.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }
        return LinkPreviewMetadata(url = url, title = title, imageUrl = imageUrl)
    }

    private fun decodeHtmlEntities(input: String): String =
        input
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&#x27;", "'")
            .replace("&nbsp;", " ")

    private fun sha256Hex(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}

/**
 * Link preview card matching iOS `ChatLinkPreviewCard`.
 */
@Composable
internal fun ChatLinkPreviewCard(
    url: String,
    isIncoming: Boolean,
    modifier: Modifier = Modifier,
    showsDismiss: Boolean = false,
    opensOnTap: Boolean = true,
    onDismiss: (() -> Unit)? = null,
    messageTextColor: Color? = null,
    secondaryTextColor: Color? = null,
) {
    val context = LocalContext.current
    val initial = remember(url) { ChatLinkPreviewCache.cachedPreview(url) }
    var loaded by remember(url) { mutableStateOf(initial) }
    var isLoading by remember(url) { mutableStateOf(initial == null) }

    LaunchedEffect(url) {
        if (loaded == null) {
            isLoading = true
            loaded = ChatLinkPreviewCache.load(context, url)
            isLoading = false
        }
    }

    val isDark = isSystemInDarkTheme()
    val titleColor = messageTextColor ?: if (isIncoming) {
        if (isDark) Color.White else Color(0xFF1C1C1E)
    } else {
        Color.White
    }
    val subtitleColor = secondaryTextColor ?: if (isIncoming) {
        titleColor.copy(alpha = 0.65f)
    } else {
        Color.White.copy(alpha = 0.65f)
    }
    val cardFill = titleColor.copy(alpha = if (titleColor.luminance() > 0.65f) 0.14f else 0.06f)
    val hostLabel = remember(url) { ChatLinkSupport.displayHost(url) }
    val titleText = loaded?.metadata?.title?.takeIf { it.isNotBlank() } ?: hostLabel
    val shape = RoundedCornerShape(10.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(cardFill)
            .then(
                if (opensOnTap && !showsDismiss) {
                    Modifier.clickable { ChatLinkSupport.openUrl(context, url) }
                } else {
                    Modifier
                },
            ),
    ) {
        val previewBitmap = loaded?.bitmap
        if (previewBitmap != null) {
            Image(
                bitmap = previewBitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp),
            )
        } else if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .background(titleColor.copy(alpha = 0.06f)),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    color = titleColor.copy(alpha = 0.55f),
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = titleText,
                    color = titleColor,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = hostLabel.uppercase(Locale.US),
                    color = subtitleColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (showsDismiss && onDismiss != null) {
                Spacer(Modifier.width(2.dp))
                Icon(
                    imageVector = Icons.Default.Cancel,
                    contentDescription = "Remove link preview",
                    tint = subtitleColor.copy(alpha = 0.85f),
                    modifier = Modifier
                        .size(18.dp)
                        .clickable(onClick = onDismiss),
                )
            }
        }
    }
}
