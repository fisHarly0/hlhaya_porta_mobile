package com.hlhaya.porta

import android.content.ClipData
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import com.hlhaya.porta.ui.chat.formatUserBubbleText
import com.hlhaya.porta.ui.chat.resolvePhotoGridSpec
import com.hlhaya.porta.ui.theme.parseSnapshot
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test

/** Contract checks for single & multi-image prompts, ClipData parsing, PhotoDeck bounds, payload serialization, and PhotoStore isolation. */
class VisionSmoke {
    private fun samplePhoto(color: Int): PhotoData {
        val src = Bitmap.createBitmap(320, 240, Bitmap.Config.ARGB_8888)
        src.eraseColor(color)
        val png = ByteArrayOutputStream().use { out ->
            check(src.compress(Bitmap.CompressFormat.PNG, 100, out))
            out.toByteArray()
        }
        src.recycle()
        return PhotoData.read(ByteArrayInputStream(png))
    }

    @Test fun imageOnlyPromptAndShownContracts() {
        check(PhotoCapture.resolvePrompt("", true) == PhotoCapture.IMAGE_ONLY_PROMPT)
        check(PhotoCapture.resolvePrompt("   ", true) == PhotoCapture.IMAGE_ONLY_PROMPT)
        check(PhotoCapture.resolveShown("", true) == "[图片] 识别图片")
        check(PhotoCapture.resolveShown("   ", true).startsWith("[图片] "))
        check(PhotoCapture.resolvePrompt("  这张图写了什么  ", true) == "这张图写了什么")
        check(PhotoCapture.resolveShown("  这张图写了什么  ", true) == "[图片] 这张图写了什么")
        check(PhotoCapture.resolvePrompt("  你好  ", false) == "你好")
        check(PhotoCapture.resolveShown("  你好  ", false) == "你好")

        // Multi-image prompt & shown marker invariants
        check(PhotoCapture.resolvePrompt("", 3) == PhotoCapture.MULTI_IMAGE_ONLY_PROMPT)
        check(PhotoCapture.resolveShown("", 3) == "[图片] 识别 3 张图片")
        check(PhotoCapture.resolveShown("  对比这两张图  ", 2) == "[图片] 对比这两张图")

        check(formatUserBubbleText("[图片] 识别图片", true).isEmpty())
        check(formatUserBubbleText("[图片] 识别图片", false) == "[图片] 识别图片")
        check(formatUserBubbleText("[图片] 识别 3 张图片", true).isEmpty())
        check(formatUserBubbleText("[图片] 识别 3 张图片", false) == "[图片] 识别 3 张图片")
        check(formatUserBubbleText("[图片] 看看这是啥", true) == "看看这是啥")
        check(formatUserBubbleText("普通问题", true) == "普通问题")
    }

    @Test fun pickerIntentAndClipDataMultiUriExtraction() {
        val pick = PhotoCapture.createPickIntent()
        check(pick.action == Intent.ACTION_OPEN_DOCUMENT)
        check(pick.type == "image/*")
        check(pick.getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE, false))

        val u1 = Uri.parse("content://media/external/images/media/101")
        val u2 = Uri.parse("content://media/external/images/media/102")
        val u3 = Uri.parse("content://media/external/images/media/103")
        val badFile = Uri.parse("file:///sdcard/secret.jpg")

        // Multi-select in Android Photo Picker / DocumentsUI sets data=null and populates clipData
        val clip = ClipData.newRawUri("photos", u1).apply {
            addItem(ClipData.Item(u2))
            addItem(ClipData.Item(badFile))
            addItem(ClipData.Item(u1)) // duplicate ignored
            addItem(ClipData.Item(u3))
        }
        val multiResult = Intent().apply { clipData = clip }
        val extracted = PhotoCapture.extractContentUris(multiResult)
        check(extracted == listOf(u1, u2, u3))
    }

    @Test fun photoDeckBoundsRemoveAtAndBatchMerge() {
        check(PhotoCapture.MAX_PHOTOS == 20)
        val deck = PhotoCapture.Deck()
        val samples = (0 until (PhotoCapture.MAX_PHOTOS + 1)).map { i ->
            samplePhoto(Color.rgb((20 + i * 11) % 256, 90, 150))
        }
        for (i in 0 until PhotoCapture.MAX_PHOTOS) {
            check(deck.add(samples[i]) == PhotoCapture.Deck.AddResult.ADDED)
        }
        check(deck.count() == PhotoCapture.MAX_PHOTOS)
        check(deck.remainingSlots() == 0)
        check(deck.add(samples.last()) == PhotoCapture.Deck.AddResult.LIMIT_COUNT)

        // Verify 3x3 +N overflow collapse spec for 1..20 photos
        check(resolvePhotoGridSpec(1).let { it.columns == 1 && it.visibleCount == 1 && it.overflowCount == 0 })
        check(resolvePhotoGridSpec(4).let { it.columns == 2 && it.visibleCount == 4 && it.overflowCount == 0 })
        check(resolvePhotoGridSpec(9).let { it.columns == 3 && it.visibleCount == 9 && it.overflowCount == 0 })
        check(resolvePhotoGridSpec(20).let { it.columns == 3 && it.visibleCount == 9 && it.overflowCount == 11 })

        val secondUrl = deck.urls()[1]
        check(deck.removeAt(1))
        check(deck.count() == PhotoCapture.MAX_PHOTOS - 1)
        check(secondUrl !in deck.urls())

        val shareDeck = PhotoCapture.Deck()
        val outcome = PhotoCapture.mergeBatch(shareDeck, samples.take(3), false, 0, true)
        check(outcome.added == 3 && shareDeck.count() == 3)
        check(outcome.notice.contains("3 张分享图片"))

        // autoSend overlay attach must isolate the cropped image via replaceSingle rather than bundling prior unsent photos
        val freshSample = samplePhoto(Color.rgb(210, 120, 40))
        check(shareDeck.replaceSingle(freshSample) == PhotoCapture.Deck.AddResult.ADDED)
        check(shareDeck.count() == 1 && shareDeck.urls() == listOf(freshSample.url))
        freshSample.preview.recycle()
        samples.forEach { PhotoCapture.recycleQuietly(it) }
    }

    @Test fun ownedBitmapEncodeKeepsPreviewAliveAfterSourceRecycle() {
        // Simulates CropRegionActivity full-screen pass-through (edge <= 360 identity scale case)
        val src = Bitmap.createBitmap(240, 180, Bitmap.Config.ARGB_8888)
        src.eraseColor(Color.rgb(70, 130, 180))
        val encoded = PhotoData.fromOwnedBitmap(src, true)
        check(src.isRecycled) { "owned source bitmap should be recycled after encoding" }
        check(encoded.preview != null && !encoded.preview.isRecycled) { "preview must stay independent and unrecycled" }
        encoded.preview.recycle()
    }

    @Test fun multiPhotoPayloadChatBookAndSnapshotCompatibility() {
        val p1 = "data:image/jpeg;base64,AAA1"
        val p2 = "data:image/jpeg;base64,BBB2"
        val p3 = "data:image/jpeg;base64,CCC3"
        val book = ChatBook(JSONObject())
        book.completePhotos(0, "[图片] 识别 2 张图片", "第一轮回答", null, listOf("0011223344556677", "8899aabbccddeeff"))

        // AnswerVersions must still recognize [图片] turns as requiring image context on regenerate
        val versions = AnswerVersions(book, 0, 1, false)
        check(versions.needsPhoto)

        val ctx = ChatContext.plan(book.messages(0), book.messages(0).length(), "对比三张图", false)
        val payload = Relay.payloadPhotos("gpt-4o", book.messages(0), "对比三张图", true, listOf(p1, p2, p3), ctx)
        val wireMessages = payload.getJSONArray("messages")
        check(wireMessages.length() == 3)
        // Prior turn must never leak photoId / photoIds into upstream request messages
        check(!wireMessages.getJSONObject(0).has("photoId") && !wireMessages.getJSONObject(0).has("photoIds"))

        val parts: JSONArray = wireMessages.getJSONObject(2).getJSONArray("content")
        check(parts.length() == 4)
        check(parts.getJSONObject(0).getString("type") == "text")
        check(parts.getJSONObject(0).getString("text") == "对比三张图")
        check(parts.getJSONObject(1).getJSONObject("image_url").getString("url") == p1)
        check(parts.getJSONObject(2).getJSONObject("image_url").getString("url") == p2)
        check(parts.getJSONObject(3).getJSONObject("image_url").getString("url") == p3)

        // Snapshot parser must support both new multi-photo photoIds and legacy single photoId messages
        book.complete(0, "[图片] 单图老消息", "第二轮回答", null, "fedcba9876543210")
        val rootJson = JSONObject()
            .put("messages", book.messages(0))
            .put("hasPhoto", true)
            .put("photoCount", 3)
            .put("pendingHasPhoto", true)
            .put("pendingPhotoCount", 2)
        val snap = parseSnapshot(PortaUiState(true, false, "OFFICIAL", rootJson.toString(), ""))
        check(snap.photoCount == 3 && snap.pendingPhotoCount == 2)
        check(snap.messages[0].allPhotoIds == listOf("0011223344556677", "8899aabbccddeeff"))
        check(snap.messages[2].allPhotoIds == listOf("fedcba9876543210"))
    }

    @Test fun photoDataDecodeProducesSharperPreview() {
        val decoded = samplePhoto(Color.rgb(32, 128, 96))
        check(decoded.preview != null && !decoded.preview.isRecycled)
        check(decoded.jpeg != null && decoded.jpeg.isNotEmpty())
        check(maxOf(decoded.preview.width, decoded.preview.height) <= 360)
        check(decoded.url.startsWith("data:image/jpeg;base64,"))
        decoded.preview.recycle()

        // Large-batch compact decode caps long edge at 1280px so 20 high-res photos stay lightweight
        val largeBmp = Bitmap.createBitmap(1800, 1400, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.rgb(60, 100, 160)) }
        val rawJpg = ByteArrayOutputStream().use { out ->
            check(largeBmp.compress(Bitmap.CompressFormat.JPEG, 92, out))
            out.toByteArray()
        }
        largeBmp.recycle()
        val compact = PhotoData.read(ByteArrayInputStream(rawJpg), true)
        check(compact.jpeg.isNotEmpty() && compact.jpeg.size < 512 * 1024)
        compact.preview.recycle()
    }

    @Test fun photoStoreIsolationAndPersistence() {
        check(PhotoStore.validId("0123456789abcdef"))
        check(!PhotoStore.validId("../etc/passwd"))
        check(!PhotoStore.validId("base64"))
        check(!PhotoStore.validId(""))

        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val store = PhotoStore(ctx)
        val d1 = samplePhoto(Color.rgb(45, 95, 160))
        val d2 = samplePhoto(Color.rgb(160, 75, 55))

        val tempIds = store.saveAll(listOf(d1, d2), true)
        check(tempIds.size == 2 && tempIds.all { PhotoStore.validId(it) })
        tempIds.forEach { tid ->
            check(!File(ctx.filesDir, "sent_photos/$tid.jpg").exists()) { "temporary chat photo must never hit disk" }
            check(store.load(tid) != null)
        }
        store.clearTemp()
        tempIds.forEach { tid -> check(store.load(tid) == null) }

        val savedIds = store.saveAll(listOf(d1, d2), false)
        check(savedIds.size == 2 && savedIds.all { PhotoStore.validId(it) })
        savedIds.forEach { sid ->
            val savedFile = File(ctx.filesDir, "sent_photos/$sid.jpg")
            check(savedFile.isFile && savedFile.length() > 0L)
            check(store.load(sid) != null)
            savedFile.delete()
        }
        d1.preview.recycle()
        d2.preview.recycle()
    }
}
