package com.rafi.teledrivenext.drive

import com.rafi.teledrivenext.core.telegram.DriveFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DriveLogicTest {
    private fun file(id: Long, name: String, size: Long = 100, date: Int = 1, caption: String? = null) = DriveFile(
        messageId = id, fileId = id.toInt(), name = name, sizeBytes = size,
        mimeType = "application/octet-stream", dateEpochSeconds = date,
        localPath = null, isDownloaded = false, caption = caption,
    )

    @Test fun classifyByMimeAndExtension() {
        assertEquals(FileKind.Image, classifyFile("a.bin", "image/jpeg"))
        assertEquals(FileKind.Video, classifyFile("movie.mkv", "application/octet-stream"))
        assertEquals(FileKind.Audio, classifyFile("song.mp3", ""))
        assertEquals(FileKind.Pdf, classifyFile("doc.pdf", ""))
        assertEquals(FileKind.Document, classifyFile("notes.docx", ""))
        assertEquals(FileKind.Archive, classifyFile("pack.zip", ""))
        assertEquals(FileKind.Apk, classifyFile("app.apk", ""))
        assertEquals(FileKind.Other, classifyFile("data.xyz", ""))
    }

    @Test fun searchFiltersByNameCaseInsensitive() {
        val files = listOf(file(1, "Report.pdf"), file(2, "photo.jpg"))
        assertEquals(listOf("Report.pdf"), filterDriveFiles(files, "report").map { it.name })
        assertEquals(2, filterDriveFiles(files, "  ").size)
        assertTrue(filterDriveFiles(files, "zzz").isEmpty())
    }

    @Test fun sortingModes() {
        val files = listOf(
            file(1, "b.txt", size = 300, date = 10),
            file(2, "a.txt", size = 100, date = 30),
            file(3, "c.txt", size = 200, date = 20),
        )
        assertEquals(listOf("a.txt","b.txt","c.txt"), sortDriveFiles(files, DriveSort.Name).map { it.name })
        assertEquals(2L, sortDriveFiles(files, DriveSort.DateNewest).first().messageId)
        assertEquals(1L, sortDriveFiles(files, DriveSort.DateOldest).first().messageId)
        assertEquals(1L, sortDriveFiles(files, DriveSort.SizeLargest).first().messageId)
        assertEquals(2L, sortDriveFiles(files, DriveSort.SizeSmallest).first().messageId)
    }

    @Test fun folderCreateMoveRenameDeleteToRoot() {
        val files = listOf(file(1, "a.txt"), file(2, "b.txt"))
        var state = FolderState().createFolder("Docs", 1000, id = "f1")
        state = state.moveFile(1, "f1")
        assertEquals(listOf("a.txt"), state.filesIn(files, "f1").map { it.name })
        assertEquals(listOf("b.txt"), state.filesIn(files, null).map { it.name })
        assertEquals(1, state.countIn(files, "f1"))
        state = state.renameFolder("f1", "Documents")
        assertEquals("Documents", state.folder("f1")?.name)
        state = state.deleteFolder("f1")
        assertTrue(state.folders.isEmpty())
        // Files are never deleted with the folder: both back at root.
        assertEquals(2, state.filesIn(files, null).size)
    }

    @Test(expected = IllegalArgumentException::class)
    fun duplicateFolderNameRejected() {
        FolderState().createFolder("Docs", 1, id = "a").createFolder("docs", 2, id = "b")
    }

    @Test fun folderCodecRoundTrip() {
        val state = FolderState()
            .createFolder("আমার ফোল্ডার / test", 1234, id = "f1")
            .moveFile(42, "f1")
        val decoded = FolderStateCodec.decode(FolderStateCodec.encode(state))
        assertEquals(state.folders, decoded.folders)
        assertEquals(state.assignments, decoded.assignments)
    }

    @Test fun folderCategoryPersistedAndLegacyMigratesToGeneral() {
        val state = FolderState()
            .createFolder("Movies", 1000, id = "m1", category = FolderCategory.Movies)
            .createFolder("Study", 1001, id = "s1")
            .setCategory("s1", FolderCategory.Study)
        val decoded = FolderStateCodec.decode(FolderStateCodec.encode(state))
        assertEquals(FolderCategory.Movies, decoded.folder("m1")?.category)
        assertEquals(FolderCategory.Study, decoded.folder("s1")?.category)
        // Pre-0.5.0 line without category field migrates to General.
        val legacyName = java.util.Base64.getUrlEncoder().withoutPadding()
            .encodeToString("Old".toByteArray(Charsets.UTF_8))
        val legacy = FolderStateCodec.decode("F\told1\t123\t$legacyName\t\n")
        assertEquals(FolderCategory.General, legacy.folder("old1")?.category)
        val legacy4 = FolderStateCodec.decode("F\told2\t124\t$legacyName\n")
        assertEquals(FolderCategory.General, legacy4.folder("old2")?.category)
    }

    @Test fun storageBreakdownFractionsAndBadgeLabels() {
        val files = listOf(
            file(1, "a.jpg", size = 100).copy(mimeType = "image/jpeg"),
            file(2, "b.mkv", size = 300).copy(mimeType = "video/x-matroska"),
            file(3, "c.pdf", size = 100).copy(mimeType = "application/pdf"),
            file(4, "d.zip", size = 100),
        )
        val breakdown = storageBreakdown(files)
        assertEquals(listOf("Photos","Videos","Documents","Audio","Other"),
            breakdown.map { it.label })
        assertEquals(0.5f, breakdown[1].fraction, 0.001f)
        assertEquals(1.0f, breakdown.sumOf { it.fraction.toDouble() }.toFloat(), 0.001f)
        assertEquals(0f, storageBreakdown(emptyList()).sumOf { it.fraction.toDouble() }.toFloat(), 0.001f)
        assertEquals("PDF", fileBadgeLabel("x.pdf", ""))
        assertEquals("MKV", fileBadgeLabel("movie.mkv", ""))
        assertEquals("IMG", fileBadgeLabel("noext", "image/png"))
    }

    @Test fun backupDedupeDecisions() {
        val ledger = mapOf(
            "a.txt" to BackupLedgerEntry("a.txt", 100, 500, "hash1"),
            "b.txt" to BackupLedgerEntry("b.txt", 200, 600, null),
        )
        assertEquals(BackupDecision.UploadNew,
            backupDecision(BackupCandidate("new.txt", 1, 1), ledger))
        assertEquals(BackupDecision.SkipUnchanged,
            backupDecision(BackupCandidate("a.txt", 999, 999, "hash1"), ledger))
        assertEquals(BackupDecision.UploadChanged,
            backupDecision(BackupCandidate("a.txt", 100, 500, "hash2"), ledger))
        assertEquals(BackupDecision.SkipUnchanged,
            backupDecision(BackupCandidate("b.txt", 200, 600), ledger))
        assertEquals(BackupDecision.UploadChanged,
            backupDecision(BackupCandidate("b.txt", 201, 600), ledger))
        assertEquals(BackupDecision.UploadChanged,
            backupDecision(BackupCandidate("b.txt", 200, 601), ledger))
    }

    @Test fun backupLedgerCodecRoundTrip() {
        val entries = listOf(BackupLedgerEntry("dir/ফাইল.txt", 10, 20, "abc"))
        val decoded = BackupLedgerCodec.decode(BackupLedgerCodec.encode(entries))
        assertEquals(entries.first(), decoded["dir/ফাইল.txt"])
    }

    @Test fun cancelledBackupItemIsSkippedUntilFileChanges() {
        val video = BackupSourceCandidate(
            "gallery:videos:42", "VID_CANCEL.mp4", 8_000_000, 1_700_000_000_000)
        val other = BackupSourceCandidate(
            "gallery:videos:43", "VID_KEEP.mp4", 4_000_000, 1_700_000_100_000)
        val merged = mergeBackupCandidates(listOf(video, other))
        val cancelled = merged.first { it.primary.key == "gallery:videos:42" }
        val keep = merged.first { it.primary.key == "gallery:videos:43" }
        val skipped = mutableMapOf<String, BackupSkipEntry>()
        markBackupSkipped(skipped, cancelled)

        assertEquals(true, isBackupSkipped(cancelled, skipped))
        assertEquals(false, isBackupSkipped(keep, skipped))
        // Manual upload is a different path: skip list is backup-only.
        assertEquals(BackupDecision.UploadNew,
            mergedBackupDecision(cancelled, emptyMap()))

        val decoded = BackupSkipCodec.decode(BackupSkipCodec.encode(skipped.values))
        assertEquals(skipped, decoded)

        val edited = mergeBackupCandidates(listOf(
            video.copy(sizeBytes = 8_000_001, lastModifiedMillis = 1_700_000_200_000),
        )).single()
        assertEquals(false, isBackupSkipped(edited, skipped))
    }

    @Test fun backupSourceMergeDedupesAcrossSources() {
        val merged = mergeBackupCandidates(listOf(
            BackupSourceCandidate("gallery:photos:7", "IMG_1.jpg", 1000, 5000),
            // Same phone file inside a chosen folder: same name/size/second.
            BackupSourceCandidate("DCIM/IMG_1.jpg", "IMG_1.jpg", 1000, 5400),
            BackupSourceCandidate("gallery:videos:9", "VID_1.mp4", 2000, 6000),
            // Duplicate key from a re-scan is ignored.
            BackupSourceCandidate("gallery:videos:9", "VID_1.mp4", 2000, 6000),
            // Same name, different size: a different file, kept.
            BackupSourceCandidate("other/IMG_1.jpg", "IMG_1.jpg", 1001, 5000),
        ))
        assertEquals(3, merged.size)
        assertEquals(
            listOf("gallery:photos:7", "DCIM/IMG_1.jpg"), merged.first().keys)
    }

    @Test fun mergedBackupDecisionUsesAnySourceLedger() {
        val merged = mergeBackupCandidates(listOf(
            BackupSourceCandidate("gallery:photos:7", "IMG_1.jpg", 1000, 5000),
            BackupSourceCandidate("DCIM/IMG_1.jpg", "IMG_1.jpg", 1000, 5000),
        )).single()
        // Backed up earlier from the folder source only.
        val ledger = mapOf(
            "DCIM/IMG_1.jpg" to BackupLedgerEntry("DCIM/IMG_1.jpg", 1000, 5000, null))
        assertEquals(BackupDecision.SkipUnchanged,
            mergedBackupDecision(merged, ledger))
        assertEquals(BackupDecision.UploadNew,
            mergedBackupDecision(merged, emptyMap()))
        // Exact hash backed up under an unrelated key also skips.
        val hashed = MergedBackupCandidate(
            BackupSourceCandidate("gallery:photos:8", "x.jpg", 5, 5, "abc"),
            listOf("gallery:photos:8"))
        assertEquals(BackupDecision.SkipUnchanged, mergedBackupDecision(
            hashed, mapOf("old" to BackupLedgerEntry("old", 5, 5, "abc"))))
    }

    @Test fun backupTreeCodecRoundTrip() {
        val trees = listOf(
            BackupTree("content://tree/primary%3ADCIM", "DCIM"),
            BackupTree("content://tree/1234-ABCD%3APhotos", "ছবি"),
            BackupTree("content://tree/primary%3ADCIM", "dup"),
        )
        val decoded = BackupTreeCodec.decode(BackupTreeCodec.encode(trees))
        assertEquals(2, decoded.size)
        assertEquals("ছবি", decoded[1].label)
        assertEquals(emptyList<BackupTree>(), BackupTreeCodec.decode("garbage"))
        assertEquals(emptyList<BackupTree>(), BackupTreeCodec.decode(null))
    }

    @Test fun starredToggleAndCodecRoundTrip() {
        var state = FolderState().createFolder("Docs", 1000, id = "f1")
        state = state.toggleStar(7).toggleStar(9)
        assertTrue(state.isStarred(7))
        state = state.toggleStar(7)
        assertEquals(setOf(9L), state.starred)
        val decoded = FolderStateCodec.decode(FolderStateCodec.encode(state))
        assertEquals(setOf(9L), decoded.starred)
        assertEquals(1, decoded.folders.size)
        // Removing a file also removes its star.
        assertTrue(decoded.removeFile(9).starred.isEmpty())
        // Legacy data without star lines still decodes.
        assertTrue(FolderStateCodec.decode("").starred.isEmpty())
    }

    @Test fun pinnedFolderToggleCodecAndDelete() {
        var state = FolderState().createFolder("Docs", 1000, id = "f1")
            .createFolder("Videos", 1000, id = "f2")
        state = state.togglePin("f1")
        assertTrue(state.isPinned("f1"))
        val decoded = FolderStateCodec.decode(FolderStateCodec.encode(state))
        assertEquals(setOf("f1"), decoded.pinnedFolderIds)
        // Pin for a deleted/unknown folder is dropped on decode + delete.
        assertTrue(decoded.deleteFolder("f1").pinnedFolderIds.isEmpty())
        assertTrue(FolderStateCodec.decode("P\tghost").pinnedFolderIds.isEmpty())
        assertTrue(decoded.togglePin("f1").pinnedFolderIds.isEmpty())
    }

    @Test fun wideLayoutBreakpoint() {
        assertEquals(false, isWideLayout(599))
        assertEquals(false, isWideLayout(839))
        assertEquals(true, isWideLayout(840))
        assertEquals(true, isWideLayout(1280))
    }

    @Test fun recentStarredMediaViews() {
        val files = listOf(
            file(1, "old.pdf", date = 10),
            file(2, "photo.jpg", date = 30),
            file(3, "movie.mp4", date = 20),
        )
        assertEquals(listOf(2L, 3L, 1L), recentFiles(files).map { it.messageId })
        assertEquals(listOf(3L), starredFiles(files, setOf(3L)).map { it.messageId })
        assertEquals(listOf(2L, 3L), mediaFiles(files).map { it.messageId })
    }

    @Test fun backupDestinationNaming() {
        assertEquals("Auto Backup – Gallery Photos",
            backupDestinationFolderName("Gallery Photos"))
        assertEquals("Auto Backup – PhotosEditor",
            backupDestinationFolderName("DCIM/PhotosEditor"))
        assertEquals("Auto Backup – Files", backupDestinationFolderName("  "))
    }

    @Test fun captionMetadataRoundTrip() {
        val taken = java.time.LocalDate.of(2024, 12, 12)
            .atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val caption = takenCaption(taken, FileKind.Image, "Chattogram, Bangladesh",
            22.3569, 91.7832, "Gallery Photos")
        // Human-only caption: no ugly machine line (1.0.1).
        assertEquals(
            "📷 Photo • 12 Dec 2024 • Chattogram, Bangladesh • Gallery Photos",
            caption)
        assertEquals(false, caption.contains("tgdrive:"))
        assertEquals(taken, parseTakenCaption(caption))
        assertEquals("Chattogram, Bangladesh", parseCaptionPlace(caption))
        assertEquals(true, hasHumanDateLabel(caption))
        val video = takenCaption(taken, FileKind.Video, null, null, null,
            "Gallery Videos")
        assertEquals("🎬 Video • 12 Dec 2024 • Gallery Videos", video)
        assertEquals(null, parseCaptionPlace(video))
        // Old captions with machine line still parse, and need relabel.
        val old = "🎬 Video • 16 Jul 2022 • Gallery videos\n" +
            "tgdrive:taken=1657971108000"
        assertEquals(1657971108000L, parseTakenCaption(old))
        assertEquals(false, hasHumanDateLabel(old))
        assertEquals(null, parseCaptionPlace(old))
    }

    @Test fun dateSearchAndFilenameFallback() {
        val caption = takenCaption(
            java.time.LocalDate.of(2023, 1, 5)
                .atStartOfDay(java.time.ZoneId.systemDefault())
                .toInstant().toEpochMilli(), FileKind.Image, "Dhaka, Bangladesh")
        val files = listOf(
            file(1, "IMG_20240115_101010.jpg"),
            file(2, "photo.jpg", caption = caption),
            file(3, "notes.txt"),
        )
        assertEquals(listOf(1L), filterDriveFiles(files, "2024").map { it.messageId })
        assertEquals(listOf(1L), filterDriveFiles(files, "January 2024").map { it.messageId })
        assertEquals(listOf(1L), filterDriveFiles(files, "জানুয়ারি ২০২৪").map { it.messageId })
        assertEquals(listOf(2L), filterDriveFiles(files, "2023").map { it.messageId })
        assertEquals(listOf(2L), filterDriveFiles(files, "dhaka").map { it.messageId })
        assertEquals(TakenDateSource.Filename, fileTakenDate(files[0]).source)
        assertEquals(TakenDateSource.Caption, fileTakenDate(files[1]).source)
        assertEquals("15 Jan 2024", fileDateLabel(files[0]))
        assertEquals("5 Jan 2023 · Dhaka, Bangladesh", fileDateLabel(files[1]))
        assertTrue(fileDateLabel(files[2]).startsWith("Uploaded "))
        assertEquals(listOf("Dhaka, Bangladesh" to 1), placesWithCounts(files))
        assertEquals(DateQuery(2024, 1), parseDateQuery("2024-01"))
        assertEquals(null, parseDateQuery("hello"))
    }

    @Test fun mediaTimelineAndTakenSort() {
        val files = listOf(
            file(1, "IMG_20230101.jpg"),
            file(2, "IMG_20241212.jpg"),
            file(3, "IMG_20241220.jpg"),
        )
        val timeline = mediaTimeline(files)
        assertEquals("December 2024", timeline[0].first)
        assertEquals(listOf(3L, 2L), timeline[0].second.map { it.messageId })
        assertEquals(3L, sortDriveFiles(files, DriveSort.TakenNewest).first().messageId)
    }

    @Test fun overlappingSourcesDedupeAndRepeatRunSkips() {
        // Same screenshot seen by Gallery Photos, Screenshots and custom DCIM.
        val candidates = listOf(
            BackupSourceCandidate("gallery:photos:7", "Screenshot_1.png", 500, 1700000000000),
            BackupSourceCandidate("gallery:screenshots:7", "Screenshot_1.png", 500, 1700000000000),
            BackupSourceCandidate("DCIM/Screenshot_1.png", "Screenshot_1.png", 500, 1700000000000),
            BackupSourceCandidate("gallery:photos:8", "IMG_2.jpg", 900, 1700000001000),
        )
        val merged = mergeBackupCandidates(candidates)
        assertEquals(2, merged.size)
        assertEquals(3, merged[0].keys.size)
        // After first run ledger has every key; repeat run skips all.
        val ledger = merged.flatMap { group ->
            group.keys.map { key ->
                key to BackupLedgerEntry(key, group.primary.sizeBytes,
                    group.primary.lastModifiedMillis)
            }
        }.toMap()
        merged.forEach {
            assertEquals(BackupDecision.SkipUnchanged, mergedBackupDecision(it, ledger))
        }
        // Even if only one source key was recorded, overlap still skips.
        val partial = mapOf("DCIM/Screenshot_1.png" to BackupLedgerEntry(
            "DCIM/Screenshot_1.png", 500, 1700000000000))
        assertEquals(BackupDecision.SkipUnchanged,
            mergedBackupDecision(merged[0], partial))
    }

    @Test fun memoriesOnThisDayPreviousYearsOnly() {
        val today = java.time.LocalDate.of(2026, 12, 23)
        val files = listOf(
            file(1, "IMG_20241223.jpg"),
            file(2, "IMG_20251223.jpg"),
            file(3, "IMG_20261223.jpg"),
            file(4, "IMG_20241224.jpg"),
        )
        assertEquals(listOf(2L, 1L),
            memoriesOnThisDay(files, today).map { it.messageId })
    }

    @Test fun bottomTabTapClearsSubpage() {
        val stuck = openDriveSubpage(DriveNavState(tab = "tools"), "cleanup")
        assertEquals("cleanup", stuck.subpage)
        val home = selectDriveTab("home")
        assertEquals("home", home.tab)
        assertEquals(null, home.subpage)
        assertEquals("Main", home.view)
        assertEquals(false, home.galleryOpen)
        for (tab in listOf("home", "drive", "transfers", "tools")) {
            assertEquals(null, selectDriveTab(tab).subpage)
        }
    }

    @Test fun cloudDedupeSkipsPreExistingFilesOncePerCopy() {
        // Rafi's duplicates: already in cloud, ledger never knew them.
        val cloud = CloudFileIndex(listOf(
            "VID_20240209.mp4" to 1000L,
            "VID_20240414.mp4" to 2000L,
            "IMG_7745.jpg" to 300L,
        ))
        assertEquals(true, cloud.consume("vid_20240209.MP4", 1000L))
        assertEquals(true, cloud.consume("IMG_7745.jpg", 300L))
        // Same name, different size = different file, must upload.
        assertEquals(false, cloud.consume("VID_20240414.mp4", 999L))
        // One cloud copy satisfies one candidate only.
        assertEquals(true, cloud.consume("VID_20240414.mp4", 2000L))
        assertEquals(false, cloud.consume("VID_20240414.mp4", 2000L))
        // Just-uploaded files join the index (no double-send this run).
        cloud.add("NEW.mp4", 500L)
        assertEquals(true, cloud.consume("new.mp4", 500L))
        assertEquals(false, cloud.consume("new.mp4", 500L))
    }

    @Test fun backupStopController() {
        val stop = BackupStopController()
        assertEquals(false, stop.stopRequested)
        stop.requestStop()
        assertEquals(true, stop.stopRequested)
        stop.reset()
        assertEquals(false, stop.stopRequested)
    }

    @Test fun fileNameForUiKeepsExtensionTogether() {
        val shown = fileNameForUi("holiday-clip.mp4")
        assertTrue(shown.contains("\u2060.\u2060mp4"))
        assertEquals("holiday-clip.mp4", shown.replace("\u2060", ""))
        assertEquals("README", fileNameForUi("README"))
        assertEquals("archive.tar.gz", fileNameForUi("archive.tar.gz").replace("\u2060", ""))
    }

    @Test fun mergeDuplicateAutoBackupFoldersKeepsFiles() {
        val files = listOf(file(1, "a.jpg"), file(2, "b.jpg"), file(3, "c.jpg"))
        var state = FolderState()
            .createFolder("Auto Backup", 1L, id = "empty")
            .createFolder("Auto Backup – Gallery Photos", 2L, id = "photos")
            .moveFile(1, "photos")
            .moveFile(2, "photos")
        // Codec/load path can still surface two folders that normalize equal.
        state = state.copy(
            folders = state.folders + DriveFolder(
                "photos-dup", "Auto Backup - Gallery Photos", 3L,
            ),
            assignments = state.assignments + (3L to "photos-dup"),
        )
        val merged = mergeDuplicateAutoBackupFolders(state)
        assertEquals(1, merged.folders.size)
        assertEquals("Auto Backup – Gallery Photos", merged.folders.single().name)
        assertEquals(3, merged.countIn(files, merged.folders.single().id))
        assertEquals(merged.folders.single().id, merged.assignments[3])
        // Cloud file identities are unchanged; only local folder metadata moved.
        assertEquals(listOf(1L, 2L, 3L), files.map { it.messageId })
    }

    @Test fun emptyLegacyAutoBackupFolderIsPrunedWhenSourceFoldersExist() {
        var state = FolderState()
            .createFolder("Auto Backup", 1L, id = "legacy")
            .createFolder("Auto Backup – Gallery Photos", 2L, id = "photos")
            .moveFile(1, "photos")
        state = pruneEmptyLegacyAutoBackup(state)
        assertEquals(listOf("Auto Backup – Gallery Photos"), state.folders.map { it.name })
        assertEquals("photos", state.assignments[1])
    }

    @Test fun legacyAutoBackupWithFilesIsKept() {
        var state = FolderState()
            .createFolder("Auto Backup", 1L, id = "legacy")
            .createFolder("Auto Backup – Gallery Photos", 2L, id = "photos")
            .moveFile(9, "legacy")
        state = pruneEmptyLegacyAutoBackup(state)
        assertEquals(2, state.folders.size)
        assertEquals("legacy", state.assignments[9])
    }

    @Test fun loneLegacyAutoBackupFolderIsKept() {
        val state = FolderState().createFolder("Auto Backup", 1L, id = "legacy")
        assertEquals(state, pruneEmptyLegacyAutoBackup(state))
    }

    @Test fun fileNameEllipsisKeepsExtension() {
        assertEquals("clip.mp4", ellipsizeFileName("clip.mp4", 20))
        val shortened = ellipsizeFileName("holiday-video-final.mp4", 12)
        assertTrue(shortened.endsWith(".mp4"))
        assertTrue(shortened.contains("…"))
        assertEquals(false, shortened.contains("1.m"))
        assertTrue(shortened.length <= 12)
    }
}
