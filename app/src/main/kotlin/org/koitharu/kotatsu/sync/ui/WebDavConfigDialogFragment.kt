package org.koitharu.kotatsu.sync.ui

import android.content.DialogInterface
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.appcompat.app.AlertDialog
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import org.koitharu.kotatsu.R
import org.koitharu.kotatsu.core.prefs.AppSettings
import org.koitharu.kotatsu.core.ui.AlertDialogFragment
import org.koitharu.kotatsu.core.util.ext.getDisplayMessage
import org.koitharu.kotatsu.databinding.DialogWebdavConfigBinding
import org.koitharu.kotatsu.sync.data.cloud.CloudSyncProvider
import org.koitharu.kotatsu.sync.data.cloud.WebDavClient
import javax.inject.Inject

@AndroidEntryPoint
class WebDavConfigDialogFragment : AlertDialogFragment<DialogWebdavConfigBinding>() {

	@Inject
	lateinit var settings: AppSettings

	@Inject
	lateinit var webDavClient: WebDavClient

	override fun onCreateViewBinding(
		inflater: LayoutInflater,
		container: ViewGroup?,
	) = DialogWebdavConfigBinding.inflate(inflater, container, false)

	override fun onBuildDialog(builder: MaterialAlertDialogBuilder): MaterialAlertDialogBuilder {
		return super.onBuildDialog(builder)
			.setTitle(R.string.cloud_sync_webdav_config)
			.setPositiveButton(R.string.save, null)
			.setNeutralButton(R.string.test_connection, null)
			.setNegativeButton(android.R.string.cancel, null)
	}

	override fun onViewBindingCreated(
		binding: DialogWebdavConfigBinding,
		savedInstanceState: Bundle?,
	) {
		super.onViewBindingCreated(binding, savedInstanceState)
		if (savedInstanceState == null) {
			binding.editUrl.setText(settings.cloudSyncWebDavUrl.orEmpty())
			binding.editFolder.setText(settings.cloudSyncWebDavFolder)
			binding.editUsername.setText(settings.cloudSyncWebDavUser.orEmpty())
			binding.editPassword.setText(settings.cloudSyncWebDavPass.orEmpty())
		}
	}

	override fun onStart() {
		super.onStart()
		val alertDialog = dialog as? AlertDialog ?: return
		alertDialog.getButton(DialogInterface.BUTTON_POSITIVE)?.setOnClickListener {
			saveAndDismiss()
		}
		alertDialog.getButton(DialogInterface.BUTTON_NEUTRAL)?.setOnClickListener {
			testConnection(alertDialog)
		}
	}

	private fun currentConfig(): WebDavClient.WebDavConfig {
		val b = requireViewBinding()
		return WebDavClient.WebDavConfig(
			serverUrl = b.editUrl.text?.toString().orEmpty(),
			folderPath = b.editFolder.text?.toString()?.trim()?.ifEmpty { WebDavClient.DEFAULT_FOLDER }
				?: WebDavClient.DEFAULT_FOLDER,
			username = b.editUsername.text?.toString()?.trim()?.ifEmpty { null },
			password = b.editPassword.text?.toString()?.ifEmpty { null },
		)
	}

	private fun saveAndDismiss() {
		val config = currentConfig()
		val binding = requireViewBinding()
		if (!config.isConfigured) {
			binding.layoutUrl.error = getString(R.string.invalid_value_message)
			return
		}
		binding.layoutUrl.error = null
		settings.cloudSyncProvider = CloudSyncProvider.WEBDAV
		settings.cloudSyncWebDavUrl = config.serverUrl
		settings.cloudSyncWebDavFolder = config.folderPath
		settings.cloudSyncWebDavUser = config.username
		settings.cloudSyncWebDavPass = config.password
		parentFragmentManager.setFragmentResult(REQUEST_KEY, bundleOf())
		dismiss()
	}

	private fun testConnection(alertDialog: AlertDialog) {
		val binding = requireViewBinding()
		val config = currentConfig()
		if (!config.isConfigured) {
			binding.layoutUrl.error = getString(R.string.invalid_value_message)
			return
		}
		binding.layoutUrl.error = null
		binding.textStatus.isVisible = true
		binding.textStatus.setText(R.string.loading_)
		val neutralBtn = alertDialog.getButton(DialogInterface.BUTTON_NEUTRAL)
		neutralBtn?.isEnabled = false
		lifecycleScope.launch {
			try {
				webDavClient.testConnection(config)
				binding.textStatus.setText(R.string.connection_ok)
			} catch (e: Throwable) {
				binding.textStatus.text = e.getDisplayMessage(resources)
			} finally {
				neutralBtn?.isEnabled = true
			}
		}
	}

	companion object {
		private const val TAG = "WebDavConfigDialogFragment"
		const val REQUEST_KEY = "webdav_config"

		fun show(fm: FragmentManager) {
			WebDavConfigDialogFragment().show(fm, TAG)
		}
	}
}
