package org.phellang.tools.http

import org.phellang.tools.model.PhpDocPage
import java.io.File
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.util.zip.ZipFile

/**
 * Fetches the DocBook pages of PHP's functions and methods from the official php/doc-en repository.
 *
 * Downloads `master` as one archive, which GitHub labels with its commit. That keeps the snapshot consistent and
 * stays clear of the GitHub API, whose anonymous limit is 60 requests an hour. The pages live at
 * `reference/<extension>/functions/<name>.xml` and `reference/<extension>/<class>/<method>.xml`.
 */
class PhpDocFetcher(private val extensions: Set<String>) {

    data class Snapshot(val ref: String, val pages: List<PhpDocPage>)

    fun fetch(): Snapshot {
        val archive = File.createTempFile("doc-en", ".zip")
        try {
            download(archive)
            val snapshot = read(archive)
            println("Read ${snapshot.pages.size} pages of ${extensions.size} extensions, php/doc-en at ${snapshot.ref}")
            return snapshot
        } finally {
            archive.delete()
        }
    }

    fun read(archive: File): Snapshot = ZipFile(archive).use { zip ->
        val ref = checkNotNull(zip.comment) { "The php/doc-en archive does not say its commit" }
        val pages = zip.entries().asSequence().sortedBy { it.name }.mapNotNull { entry ->
            val extension = PAGE.matchEntire(entry.name)?.groupValues?.get(1)?.takeIf { it in extensions }
                ?: return@mapNotNull null
            PhpDocPage(extension, zip.getInputStream(entry).bufferedReader().use { it.readText() })
        }
        Snapshot(ref, pages.toList())
    }

    private fun download(target: File) {
        val client = HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build()
        val request = HttpRequest.newBuilder().uri(URI.create(ARCHIVE_URL)).timeout(DOWNLOAD_TIMEOUT)
            .header("User-Agent", "intellij-phel-support/php-doc-generator").GET().build()
        val response = client.send(request, HttpResponse.BodyHandlers.ofFile(target.toPath()))
        check(response.statusCode() == 200) { "HTTP ${response.statusCode()} for $ARCHIVE_URL" }
    }

    companion object {
        private const val ARCHIVE_URL = "https://codeload.github.com/php/doc-en/zip/refs/heads/master"
        private val PAGE = Regex("[^/]+/reference/([^/]+)/[^/]+/[^/]+\\.xml")
        private val CONNECT_TIMEOUT = Duration.ofSeconds(30)
        private val DOWNLOAD_TIMEOUT = Duration.ofMinutes(5)
    }
}
