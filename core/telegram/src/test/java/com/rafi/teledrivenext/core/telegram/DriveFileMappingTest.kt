package com.rafi.teledrivenext.core.telegram

import org.drinkless.tdlib.TdApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DriveFileMappingTest {
    private fun file(id: Int, size: Long) = TdApi.File(
        id, size, size,
        TdApi.LocalFile("", true, false, false, false, 0, 0, 0),
        TdApi.RemoteFile("r$id", "u$id", false, true, size),
    )

    private fun message(id: Long, content: TdApi.MessageContent) = TdApi.Message().apply {
        this.id = id; chatId = -1001L; date = 1_700_000_000; this.content = content
    }

    @Test
    fun videoMessageIsListed_regression36vs2() {
        // Telegram reclassified an uploaded .MOV document as MessageVideo.
        val video = TdApi.Video(60, 1920, 1080, "IMG_0209.MOV", "video/quicktime",
            false, true, null, null, file(7, 40_600_000))
        val mapped = driveFileFromMessage(
            message(11L, TdApi.MessageVideo(video, emptyArray(), emptyArray(), null, 0, null, false, false, false)),
            -1001L,
        )
        assertEquals("IMG_0209.MOV", mapped?.name)
        assertEquals(40_600_000L, mapped?.sizeBytes)
        assertEquals("video/quicktime", mapped?.mimeType)
        assertEquals(7, mapped?.fileId)
    }

    @Test
    fun documentPhotoAudioAnimationListed_textIgnored() {
        val doc = driveFileFromMessage(message(1L, TdApi.MessageDocument(
            TdApi.Document("a.pdf", "application/pdf", null, null, file(1, 100)), null)), -1001L)
        assertEquals("a.pdf", doc?.name)

        val photo = TdApi.Photo(false, null, arrayOf(
            TdApi.PhotoSize("s", file(2, 10), 90, 90, intArrayOf()),
            TdApi.PhotoSize("y", file(3, 999), 1280, 960, intArrayOf()),
        ))
        val mappedPhoto = driveFileFromMessage(
            message(2L, TdApi.MessagePhoto(photo, null, null, false, false, false)), -1001L)
        assertEquals(999L, mappedPhoto?.sizeBytes)
        assertEquals("image/jpeg", mappedPhoto?.mimeType)

        val audio = TdApi.Audio(10, "Song", "Singer", "song.mp3", "audio/mpeg",
            null, null, emptyArray(), file(4, 500))
        assertEquals("song.mp3", driveFileFromMessage(
            message(3L, TdApi.MessageAudio(audio, null)), -1001L)?.name)

        assertNull(driveFileFromMessage(
            message(4L, TdApi.MessageText(TdApi.FormattedText("hi", emptyArray()), null, null)), -1001L))
    }

    @Test
    fun dedupeByMessageIdAndPagingBeyond100() {
        val f = DriveFile(5L, 5, "v.mp4", 10, "video/mp4", 0, null, false, chatId = -1001L)
        assertEquals(1, dedupeDriveFiles(listOf(f, f.copy())).size)
        // 100 collected is no longer the stop point; full pages keep paging.
        assertTrue(shouldFetchMoreHistory(100, 100, 100, pagesFetched = 1))
        assertTrue(shouldFetchMoreHistory(900, 100, 100, pagesFetched = 9))
        assertEquals(false, shouldFetchMoreHistory(900, 40, 100, pagesFetched = 10))
        assertEquals(false, shouldFetchMoreHistory(10, 100, 100, pagesFetched = 50))
    }

    private fun thumbFile(id: Int, localPath: String = "", completed: Boolean = false) =
        TdApi.File(
            id, 12_000, 12_000,
            TdApi.LocalFile(localPath, true, false, false, completed, 0, 0, 0),
            TdApi.RemoteFile("t$id", "tu$id", false, true, 12_000),
        )

    @Test
    fun videoThumbnailAndMinithumbnailCaptured() {
        val mini = byteArrayOf(1, 2, 3)
        val video = TdApi.Video(
            60, 1920, 1080, "VID_1.mp4", "video/mp4", false, true,
            TdApi.Minithumbnail(40, 22, mini),
            TdApi.Thumbnail(
                TdApi.ThumbnailFormatJpeg(), 320, 180,
                thumbFile(99, "/tmp/thumb99.jpg", completed = true),
            ),
            file(7, 40_600_000),
        )
        val mapped = driveFileFromMessage(
            message(11L, TdApi.MessageVideo(video, emptyArray(), emptyArray(), null, 0, null, false, false, false)),
            -1001L,
        )
        assertEquals(99, mapped?.thumbnailFileId)
        assertEquals("/tmp/thumb99.jpg", mapped?.thumbnailLocalPath)
        assertEquals(320, mapped?.thumbnailWidth)
        assertEquals(180, mapped?.thumbnailHeight)
        assertArrayEquals(mini, mapped?.minithumbnail)
        // Thumbnail id must never be the full file id.
        assertEquals(7, mapped?.fileId)
    }

    @Test
    fun documentAndAnimationThumbnailsCaptured_notYetDownloaded() {
        val doc = driveFileFromMessage(message(1L, TdApi.MessageDocument(
            TdApi.Document(
                "VID_2.MOV", "video/quicktime",
                TdApi.Minithumbnail(40, 22, byteArrayOf(9)),
                TdApi.Thumbnail(TdApi.ThumbnailFormatWebp(), 320, 180, thumbFile(55)),
                file(8, 1000),
            ), null)), -1001L)
        assertEquals(55, doc?.thumbnailFileId)
        assertNull(doc?.thumbnailLocalPath)

        val anim = TdApi.Animation(
            3, 320, 240, "a.mp4", "video/mp4", false, null,
            TdApi.Thumbnail(TdApi.ThumbnailFormatPng(), 320, 240, thumbFile(56)),
            file(9, 2000),
        )
        val mappedAnim = driveFileFromMessage(
            message(2L, TdApi.MessageAnimation(anim, null, false, false, false)), -1001L)
        assertEquals(56, mappedAnim?.thumbnailFileId)
    }

    @Test
    fun photoPreviewUsesSmallVariantNotFullPhoto() {
        val photo = TdApi.Photo(false, TdApi.Minithumbnail(40, 30, byteArrayOf(4)), arrayOf(
            TdApi.PhotoSize("s", file(2, 10), 90, 90, intArrayOf()),
            TdApi.PhotoSize("m", file(20, 50_000), 320, 240, intArrayOf()),
            TdApi.PhotoSize("y", file(3, 999_999), 1280, 960, intArrayOf()),
        ))
        val mapped = driveFileFromMessage(
            message(2L, TdApi.MessagePhoto(photo, null, null, false, false, false)), -1001L)
        assertEquals(3, mapped?.fileId) // full photo stays the file
        assertEquals(20, mapped?.thumbnailFileId) // 320px variant is preview
    }

    @Test
    fun nonDecodableThumbnailFormatSkipped_miniKept() {
        val info = thumbnailInfo(
            TdApi.Thumbnail(TdApi.ThumbnailFormatMpeg4(), 320, 180, thumbFile(77)),
            TdApi.Minithumbnail(40, 22, byteArrayOf(5)),
        )
        assertNull(info.fileId)
        assertArrayEquals(byteArrayOf(5), info.minithumbnail)
    }

    @Test
    fun encryptedDocumentHasNoThumbnail() {
        val doc = driveFileFromMessage(message(1L, TdApi.MessageDocument(
            TdApi.Document(
                "secret.tgenc", "application/octet-stream", null,
                TdApi.Thumbnail(TdApi.ThumbnailFormatJpeg(), 320, 180, thumbFile(55)),
                file(8, 1000),
            ), null)), -1001L)
        assertNull(doc?.thumbnailFileId)
        assertNull(doc?.minithumbnail)
    }
}
