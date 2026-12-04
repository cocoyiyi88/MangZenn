package org.koitharu.kotatsu.settings

import android.accounts.AccountManager
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.format.DateUtils
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.documentfile.provider.DocumentFile
import androidx.fragment.app.FragmentResultListener
import androidx.preference.ListPreference
import androidx.preference.Preference
import com.google.android.material.snackbar.Snackbar
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koitharu.kotatsu.R
import org.koitharu.kotatsu.core.nav.router
import org.koitharu.kotatsu.core.prefs.AppSettings
import org.koitharu.kotatsu.core.ui.BasePreferenceFragment
import org.koitharu.kotatsu.core.ui.dialog.buildAlertDialog
import org.koitharu.kotatsu.core.util.ext.getDisplayMessage
import org.koitharu.kotatsu.core.util.ext.getQuantityStringSafe
import org.koitharu.kotatsu.core.util.ext.observe
import org.koitharu.kotatsu.core.util.ext.tryLaunch
import org.koitharu.kotatsu.core.util.ext.viewLifecycleScope
import org.koitharu.kotatsu.sync.data.SyncSettings
import org.koitharu.kotatsu.sync.data.cloud.CloudSyncProvider
import org.koitharu.kotatsu.sync.data.cloud.WebDavClient
import org.koitharu.kotatsu.sync.domain.CloudSyncController
import org.koitharu.kotatsu.sync.domain.SyncController
import org.koitharu.kotatsu.sync.ui.SyncHostDialogFragment
import org.koitharu.kotatsu.sync.ui.WebDavConfigDialogFragment
import org.koitharu.kotatsu.sync.work.CloudSyncWorker
import javax.inject.Inject

@AndroidEntryPoint
class SyncSettingsFragment : BasePreferenceFragment(R.string.sync_settings), FragmentResultListener {

	@Inject
	lateinit var syncSettings: SyncSettings

	@Inject
	lateinit var syncController: SyncController

	@Inject
	lateinit var cloudSyncController: CloudSyncController

	@Inject
	lateinit var cloudSyncScheduler: CloudSyncWorker.Scheduler

	private val createDriveSyncFile = registerForActivityResult(
		ActivityResultContracts.CreateDocument("application/zip"),
		::onDriveFilePicked,
	)

	private val openDriveSyncFile = registerForActivityResult(
		ActivityResultContracts.OpenDocument(),
		::onDriveFilePicked,
	)

	private var isManualCloudSyncRunning = false

	override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
		addPreferencesFromResource(R.xml.pref_sync)
		bindSyncPeriodEntries()
		bindCloudPreferences()
	}

	private fun bindSyncPeriodEntries() {
		val periods = AppSettings.SYNC_PERIODS
		findPreference<ListPreference>(AppSettings.KEY_SYNC_PERIOD)?.apply {
			entryValues = Array(periods.size) { periods[it].toString() }
			entries = Array(periods.size) { i ->
				val hours = periods[i]
				if (hours == 0) {
					getString(R.string.disabled)
				} else {
					resources.getQuantityStringSafe(R.plurals.hours, hours, hours)
				}
			}
		}
		findPreference<ListPreference>(AppSettings.KEY_CLOUD_SYNC_PERIOD)?.apply {
			entryValues = Array(periods.size) { periods[it].toString() }
			entries = Array(periods.size) { i ->
				val hours = periods[i]
				if (hours == 0) {
					getString(R.string.cloud_sync_app_open_only)
				} else {
					resources.getQuantityStringSafe(R.plurals.hours, hours, hours)
				}
			}
		}
	}

	private fun bindCloudPreferences() {
		findPreference<ListPreference>(AppSettings.KEY_CLOUD_SYNC_PROVIDER)?.apply {
			entryValues = Array(CloudSyncProvider.entries.size) { CloudSyncProvider.entries[it].name }
			entries = arrayOf(
				getString(R.string.cloud_sync_provider_none),
				getString(R.string.cloud_sync_provider_drive),
				getString(R.string.cloud_sync_provider_webdav),
			)
			setOnPreferenceChangeListener { _, newValue ->
				val selected = CloudSyncProvider.from(newValue as? String)
				viewLifecycleScope.launch {
					bindCloudSummaries(selected)
					when (selected) {
						CloudSyncProvider.GOOGLE_DRIVE -> if (settings.cloudSyncDriveUri == null) {
							promptGoogleDriveAction()
						}
						CloudSyncProvider.WEBDAV -> if (settings.cloudSyncWebDavUrl.isNullOrBlank()) {
							WebDavConfigDialogFragment.show(childFragmentManager)
						}
						CloudSyncProvider.NONE -> Unit
					}
				}
				true
			}
		}
	}

	override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
		super.onViewCreated(view, savedInstanceState)
		childFragmentManager.setFragmentResultListener(SyncHostDialogFragment.REQUEST_KEY, viewLifecycleOwner, this)
		childFragmentManager.setFragmentResultListener(WebDavConfigDialogFragment.REQUEST_KEY, viewLifecycleOwner, this)
		cloudSyncScheduler.observeIsRunning().observe(viewLifecycleOwner) { running ->
			isManualCloudSyncRunning = running
			bindCloudSyncNowState()
		}
		bindSummaries()
	}

	override fun onResume() {
		super.onResume()
		bindSummaries()
	}

	override fun onPreferenceTreeClick(preference: Preference): Boolean {
		return when (preference.key) {
			AppSettings.KEY_CLOUD_SYNC_DRIVE_SETUP -> {
				promptGoogleDriveAction()
				true
			}

			AppSettings.KEY_CLOUD_SYNC_WEBDAV_CONFIG -> {
				WebDavConfigDialogFragment.show(childFragmentManager)
				true
			}

			AppSettings.KEY_CLOUD_SYNC_NOW -> {
				triggerManualCloudSync()
				true
			}

			SyncSettings.KEY_SYNC_URL -> {
				SyncHostDialogFragment.show(childFragmentManager, null)
				true
			}

			SyncSettings.KEY_SYNC -> {
				val am = AccountManager.get(requireContext())
				val accountType = getString(R.string.account_type_sync)
				val account = am.getAccountsByType(accountType).firstOrNull()
				if (account == null) {
					syncController.addAccount(requireActivity()) {
						bindSummaries()
					}
				} else {
					if (!router.openSystemSyncSettings(account)) {
						Snackbar.make(listView, R.string.operation_not_supported, Snackbar.LENGTH_SHORT).show()
					}
				}
				true
			}

			SyncSettings.KEY_LOGOUT -> {
				val am = AccountManager.get(requireContext())
				val accountType = getString(R.string.account_type_sync)
				val account = am.getAccountsByType(accountType).firstOrNull()
				if (account != null) {
					syncController.removeAccount(requireActivity(), account) {
						bindSummaries()
					}
				}
				true
			}

			else -> super.onPreferenceTreeClick(preference)
		}
	}

	override fun onFragmentResult(requestKey: String, result: Bundle) {
		bindSummaries()
	}

	private fun promptGoogleDriveAction() {
		val items = arrayOf(
			getString(R.string.cloud_sync_drive_create_new),
			getString(R.string.cloud_sync_drive_link_existing),
		)
		buildAlertDialog(requireContext()) {
			setTitle(R.string.cloud_sync_drive_setup)
			setItems(items) { _, which ->
				val launched = if (which == 0) {
					createDriveSyncFile.tryLaunch(WebDavClient.DEFAULT_SNAPSHOT_NAME)
				} else {
					openDriveSyncFile.tryLaunch(arrayOf("application/zip", "application/octet-stream", "*/*"))
				}
				if (!launched) {
					Snackbar.make(listView, R.string.operation_not_supported, Snackbar.LENGTH_SHORT).show()
				}
			}
			setNegativeButton(android.R.string.cancel, null)
		}.show()
	}

	private fun onDriveFilePicked(uri: Uri?) {
		if (uri == null) return
		val ctx = context ?: return
		val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
		runCatching {
			ctx.contentResolver.takePersistableUriPermission(uri, flags)
		}
		settings.cloudSyncDriveUri = uri
		settings.cloudSyncProvider = CloudSyncProvider.GOOGLE_DRIVE
		findPreference<ListPreference>(AppSettings.KEY_CLOUD_SYNC_PROVIDER)?.value =
			CloudSyncProvider.GOOGLE_DRIVE.name
		bindCloudSummaries(CloudSyncProvider.GOOGLE_DRIVE)
		viewLifecycleScope.launch {
			cloudSyncScheduler.schedule()
		}
		Snackbar.make(listView, R.string.cloud_sync_drive_setup, Snackbar.LENGTH_SHORT).show()
	}

	private fun triggerManualCloudSync() {
		if (isManualCloudSyncRunning) return
		viewLifecycleScope.launch {
			isManualCloudSyncRunning = true
			bindCloudSyncNowState()
			try {
				cloudSyncController.syncNow()
				if (isAdded) {
					Snackbar.make(listView, R.string.cloud_sync_completed, Snackbar.LENGTH_SHORT).show()
				}
			} catch (ce: CancellationException) {
				throw ce
			} catch (e: Throwable) {
				if (isAdded) {
					Snackbar.make(listView, e.getDisplayMessage(resources), Snackbar.LENGTH_LONG).show()
				}
			} finally {
				isManualCloudSyncRunning = false
				if (isAdded) {
					bindCloudSummaries(settings.cloudSyncProvider)
				}
			}
		}
	}

	private fun bindHostSummary() {
		val preference = findPreference<Preference>(SyncSettings.KEY_SYNC_URL) ?: return
		preference.summary = syncSettings.syncUrl
	}

	private fun bindSummaries() {
		bindCloudSummaries(settings.cloudSyncProvider)
		bindHostSummary()
		bindSyncSummary()
	}

	private fun bindCloudSummaries(provider: CloudSyncProvider) {
		val driveUri = settings.cloudSyncDriveUri
		findPreference<Preference>(AppSettings.KEY_CLOUD_SYNC_DRIVE_SETUP)?.apply {
			isVisible = provider == CloudSyncProvider.GOOGLE_DRIVE || driveUri != null
			summary = if (driveUri != null) {
				val docName = DocumentFile.fromSingleUri(requireContext(), driveUri)?.name
					?: driveUri.lastPathSegment
					?: driveUri.toString()
				getString(R.string.cloud_sync_drive_linked, docName)
			} else {
				getString(R.string.cloud_sync_drive_not_linked)
			}
		}

		val webDavUrl = settings.cloudSyncWebDavUrl
		findPreference<Preference>(AppSettings.KEY_CLOUD_SYNC_WEBDAV_CONFIG)?.apply {
			isVisible = provider == CloudSyncProvider.WEBDAV || !webDavUrl.isNullOrBlank()
			summary = if (!webDavUrl.isNullOrBlank()) {
				val user = settings.cloudSyncWebDavUser?.let { "$it@" }.orEmpty()
				"$user$webDavUrl (${settings.cloudSyncWebDavFolder})"
			} else {
				getString(R.string.cloud_sync_webdav_not_configured)
			}
		}

		val hasProvider = provider != CloudSyncProvider.NONE
		findPreference<Preference>(AppSettings.KEY_CLOUD_SYNC_AUTO_ENABLED)?.isEnabled = hasProvider
		findPreference<Preference>(AppSettings.KEY_CLOUD_SYNC_PERIOD)?.isEnabled = hasProvider && settings.isCloudSyncAutoEnabled
		findPreference<Preference>(AppSettings.KEY_CLOUD_SYNC_WIFI_ONLY)?.isEnabled = hasProvider && settings.isCloudSyncAutoEnabled
		bindCloudSyncNowState(provider)
	}

	private fun bindCloudSyncNowState(provider: CloudSyncProvider = settings.cloudSyncProvider) {
		findPreference<Preference>(AppSettings.KEY_CLOUD_SYNC_NOW)?.apply {
			val configured = when (provider) {
				CloudSyncProvider.NONE -> false
				CloudSyncProvider.GOOGLE_DRIVE -> settings.cloudSyncDriveUri != null
				CloudSyncProvider.WEBDAV -> !settings.cloudSyncWebDavUrl.isNullOrBlank()
			}
			isEnabled = configured && !isManualCloudSyncRunning
			summary = if (isManualCloudSyncRunning) {
				getString(R.string.loading_)
			} else {
				val lastAt = settings.cloudSyncLastAt
				val status = settings.cloudSyncLastStatus
				if (lastAt > 0L) {
					val relative = DateUtils.getRelativeTimeSpanString(lastAt)
					getString(
						R.string.cloud_sync_last_format,
						relative,
						status ?: getString(R.string.cloud_sync_status_ok),
					)
				} else {
					getString(R.string.cloud_sync_never)
				}
			}
		}
	}

	private fun bindSyncSummary() {
		viewLifecycleScope.launch {
			val account = withContext(Dispatchers.Default) {
				val type = getString(R.string.account_type_sync)
				AccountManager.get(requireContext()).getAccountsByType(type).firstOrNull()
			}
			findPreference<Preference>(SyncSettings.KEY_SYNC)?.run {
				summary = when {
					account == null -> getString(R.string.sync_login)
					syncController.isEnabled(account) -> {
						val enabledSync = ArrayList<String>()
						if (syncController.isFavouritesEnabled(account)) enabledSync.add(getString(R.string.favourites))
						if (syncController.isHistoryEnabled(account)) enabledSync.add(getString(R.string.history))

						account.name + enabledSync.joinToString(", ", " (", ")")
					}

					else -> getString(R.string.disabled)
				}
			}
			findPreference<Preference>(SyncSettings.KEY_SYNC_URL)?.isEnabled = account != null
			findPreference<Preference>(SyncSettings.KEY_LOGOUT)?.isEnabled = account != null
			findPreference<Preference>(AppSettings.KEY_SYNC_PERIOD)?.isEnabled =
				account != null && syncController.isEnabled(account)
		}
	}
}
