package com.hlhaya.porta

import android.graphics.Bitmap
import android.graphics.Color
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import org.junit.Test

/** Contract checks for image-only prompts, [图片] history marker, and PhotoData preview decoding. */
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
        check(maxOf(decoded.preview.width, decoded.preview.height) <= 360)
        check(decoded.url.startsWith("data:image/jpeg;base64,"))
        decoded.preview.recycle()
    }
}
