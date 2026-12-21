package com.hlhaya.porta

import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.platform.app.InstrumentationRegistry
import com.hlhaya.porta.ui.chat.formatUserBubbleText
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import org.junit.Test

/** Contract checks for image-only prompts, [图片] history marker, PhotoData decoding, and PhotoStore isolation. */
class VisionSmoke {
    @Test fun imageOnlyPromptAndShownContracts() {
        check(PhotoCapture.resolvePrompt("", true) == PhotoCapture.IMAGE_ONLY_PROMPT)
        check(PhotoCapture.resolvePrompt("   ", true) == PhotoCapture.IMAGE_ONLY_PROMPT)
        check(PhotoCapture.resolveShown("", true) == "[图片] 识别图片")
        check(PhotoCapture.resolveShown("   ", true).startsWith("[图片] "))
        check(PhotoCapture.resolvePrompt("  这张图写了什么  ", true) == "这张图写了什么")
        check(PhotoCapture.resolveShown("  这张图写了什么  ", true) == "[图片] 这张图写了什么")
        check(PhotoCapture.resolvePrompt("  你好  ", false) == "你好")
        check(PhotoCapture.resolveShown("  你好  ", false) == "你好")

        check(formatUserBubbleText("[图片] 识别图片", true).isEmpty())
        check(formatUserBubbleText("[图片] 识别图片", false) == "[图片] 识别图片")
        check(formatUserBubbleText("[图片] 看看这是啥", true) == "看看这是啥")
        check(formatUserBubbleText("普通问题", true) == "普通问题")
    }

    @Test fun photoDataDecodeProducesSharperPreview() {
        val src = Bitmap.createBitmap(640, 480, Bitmap.Config.ARGB_8888)
        src.eraseColor(Color.rgb(32, 128, 96))
        val png = ByteArrayOutputStream().use { out ->
            check(src.compress(Bitmap.CompressFormat.PNG, 100, out))
            out.toByteArray()
        }
        src.recycle()

        val decoded = PhotoData.read(ByteArrayInputStream(png))
        check(decoded.preview != null && !decoded.preview.isRecycled)
        check(decoded.jpeg != null && decoded.jpeg.isNotEmpty())
        check(maxOf(decoded.preview.width, decoded.preview.height) <= 360)
        check(decoded.url.startsWith("data:image/jpeg;base64,"))
        decoded.preview.recycle()
    }

    @Test fun photoStoreIsolationAndPersistence() {
        check(PhotoStore.validId("0123456789abcdef"))
        check(!PhotoStore.validId("../etc/passwd"))
        check(!PhotoStore.validId("base64"))
        check(!PhotoStore.validId(""))

        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val store = PhotoStore(ctx)
        val src = Bitmap.createBitmap(320, 240, Bitmap.Config.ARGB_8888)
        src.eraseColor(Color.rgb(45, 95, 160))
        val png = ByteArrayOutputStream().use { out ->
            check(src.compress(Bitmap.CompressFormat.PNG, 100, out))
            out.toByteArray()
        }
        src.recycle()
        val decoded = PhotoData.read(ByteArrayInputStream(png))

        val tempId = store.save(decoded, true)
        check(PhotoStore.validId(tempId))
        val tempFile = File(ctx.filesDir, "sent_photos/$tempId.jpg")
        check(!tempFile.exists()) { "temporary chat photo must never hit disk" }
        check(store.load(tempId) != null)
        store.clearTemp()
        check(store.load(tempId) == null)

        val savedId = store.save(decoded, false)
        check(PhotoStore.validId(savedId))
        val savedFile = File(ctx.filesDir, "sent_photos/$savedId.jpg")
        check(savedFile.isFile && savedFile.length() > 0L)
        check(store.load(savedId) != null)
        savedFile.delete()
        decoded.preview.recycle()
    }
}
