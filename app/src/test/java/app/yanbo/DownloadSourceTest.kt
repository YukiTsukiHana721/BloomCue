package app.yanbo

import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.*
import org.junit.Test

class DownloadSourceTest {
    @Test fun webLinks() {
        val link = "https://example.org/course.mp4?token=test"
        assertEquals(DownloadSource.Link(link.toHttpUrl()), parseDownload("  $link  "))
        assertTrue(parseDownload("http://example.org/course.torrent") is DownloadSource.Link)
        for (bad in listOf("", "file:///a", "javascript:foo()", "content://x",
            "https://name:pass@example.org", "https://a.org/\nb")) assertNull(parseDownload(bad))
    }

    @Test fun magnetAndHashes() {
        val hash = "0123456789abcdef0123456789abcdef01234567"
        val magnet = DownloadSource.Magnet("magnet:?xt=urn:btih:$hash")
        assertEquals(magnet, parseDownload(hash))
        assertEquals(magnet, parseDownload(magnet.value))
        assertTrue(parseDownload("magnet:?dn=lesson&xt=urn:btih:${"A".repeat(32)}") is DownloadSource.Magnet)
        assertTrue(parseDownload("magnet:?xt=urn:btmh:1220${"b".repeat(64)}") is DownloadSource.Magnet)
        assertNull(parseDownload("magnet:?xt=urn:btih:123&dn=$hash"))
        assertNull(parseDownload("magnet:?dn=urn:btih:$hash"))
    }

    @Test fun fileNaming() {
        val link = "https://example.org/test.mp4?token=secret".toHttpUrl()
        assertEquals("test.mp4", sourceName(link, null))
        assertEquals("一+二.mkv", sourceName(link, "attachment; filename*=UTF-8''%E4%B8%80+%E4%BA%8C.mkv"))
        assertEquals("a_b.mp4", videoName("../unsafe/..\\a:b.MP4", "application/octet-stream"))
        assertEquals("BloomCue.webm", videoName("...", "video/webm"))
        assertEquals("file.mp4", videoName("file.apk", "video/mp4"))
        assertNull(videoMime("file.mp4.txt"))
    }

    @Test fun downloadedVideosAreUnassignedAndRescansKeepProgress() {
        val first = Clip("content://media/external_primary/video/media/6", "one", 60000)
        val second = first.copy(id = "content://media/external/video/media/8", title = "two")
        val previous = first.copy(id = "content://media/external/video/media/6", group = "数学", pos = 5000)
        assertEquals(listOf(previous, second), mergeVideos(listOf(previous), listOf(first, second), ""))
        assertEquals(null, Transfer("下载中", 1, -1).fraction)
        assertEquals(0.5f, Transfer("下载中", 50, 100).fraction)
    }
}
