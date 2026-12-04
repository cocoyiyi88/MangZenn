package org.koitharu.kotatsu.sync.data.cloud

enum class CloudSyncProvider {
	NONE,
	GOOGLE_DRIVE,
	WEBDAV,
	;

	companion object {
		fun from(raw: String?): CloudSyncProvider {
			return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NONE
		}
	}
}
