package org.koitharu.kotatsu.sync.data.cloud

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WebDavClientTest {

	@Test
	fun normalizesServerUrlsAndBuildsSafeFileUrls() {
		assertNull(WebDavClient.normalizeServerUrl(null))
		assertNull(WebDavClient.normalizeServerUrl("   "))

		val fileUrl = WebDavClient.buildFileUrl(
			serverUrl = "cloud.example.com/remote.php/dav/files/alice/",
			folderPath = "/MangZenn/backups/",
			fileName = WebDavClient.DEFAULT_SNAPSHOT_NAME,
		)
		assertNotNull(fileUrl)
		assertEquals(
			"https://cloud.example.com/remote.php/dav/files/alice/MangZenn/backups/mangzenn-cloud-sync.bk.zip",
			fileUrl.toString(),
		)
	}

	@Test
	fun stripsParentTraversalSegmentsFromFolderPath() {
		assertEquals(
			listOf("MangZenn", "2026"),
			WebDavClient.cleanFolderSegments("/../MangZenn/./2026/.."),
		)
	}

	@Test
	fun parsesWebDavPropfindXmlWithAndWithoutNamespacePrefixes() {
		val xml = """
			<?xml version="1.0" encoding="utf-8"?>
			<d:multistatus xmlns:d="DAV:">
			  <d:response>
			    <d:href>/remote.php/dav/files/u/MangZenn/</d:href>
			    <d:propstat>
			      <d:prop>
			        <d:resourcetype><d:collection/></d:resourcetype>
			      </d:prop>
			    </d:propstat>
			  </d:response>
			  <response>
			    <href>/remote.php/dav/files/u/MangZenn/mangzenn-cloud-sync.bk.zip</href>
			    <propstat>
			      <prop>
			        <getcontentlength>48210</getcontentlength>
			        <resourcetype/>
			      </prop>
			    </propstat>
			  </response>
			</d:multistatus>
		""".trimIndent()

		val entries = WebDavClient.parsePropfindEntries(xml)
		assertEquals(2, entries.size)
		assertTrue(entries[0].isCollection)
		assertFalse(entries[1].isCollection)
		assertEquals(48210L, entries[1].contentLength)
		assertEquals("/remote.php/dav/files/u/MangZenn/mangzenn-cloud-sync.bk.zip", entries[1].href)
	}
}
