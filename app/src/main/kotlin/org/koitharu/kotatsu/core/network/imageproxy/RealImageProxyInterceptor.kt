package org.koitharu.kotatsu.core.network.imageproxy

import coil3.intercept.Interceptor
import coil3.request.ErrorResult
import coil3.request.ImageResult
import coil3.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.plus
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okio.IOException
import org.koitharu.kotatsu.core.exceptions.CloudFlareProtectedException
import org.koitharu.kotatsu.core.prefs.AppSettings
import org.koitharu.kotatsu.core.prefs.observeAsStateFlow
import org.koitharu.kotatsu.core.util.ext.processLifecycleScope
import org.koitharu.kotatsu.parsers.util.await
import org.koitharu.kotatsu.parsers.util.isHttpOrHttps
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RealImageProxyInterceptor @Inject constructor(
	private val settings: AppSettings,
) : ImageProxyInterceptor {

	private val delegate = settings.observeAsStateFlow(
		scope = processLifecycleScope + Dispatchers.Default,
		key = AppSettings.KEY_IMAGES_PROXY,
		valueProducer = { createDelegate() },
	)

	private val fallbackProxy: WsrvNlProxyInterceptor by lazy {
		WsrvNlProxyInterceptor()
	}

	override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
		val activeDelegate = delegate.value
		if (activeDelegate != null) {
			return activeDelegate.intercept(chain)
		}
		val directResult = chain.proceed()
		if (directResult is ErrorResult &&
			isHttpRequest(chain.request.data) &&
			directResult.throwable !is CloudFlareProtectedException
		) {
			val proxiedResult = fallbackProxy.intercept(chain)
			if (proxiedResult is SuccessResult) {
				return proxiedResult
			}
		}
		return directResult
	}

	override suspend fun interceptPageRequest(request: Request, okHttp: OkHttpClient): Response {
		val activeDelegate = delegate.value
		if (activeDelegate != null) {
			return activeDelegate.interceptPageRequest(request, okHttp)
		}
		return try {
			okHttp.newCall(request).await()
		} catch (e: IOException) {
			if (e is CloudFlareProtectedException || !request.url.isHttpOrHttps) {
				throw e
			}
			try {
				fallbackProxy.interceptPageRequest(request, okHttp)
			} catch (_: IOException) {
				throw e
			}
		}
	}

	private fun isHttpRequest(data: Any?): Boolean = when (data) {
		is HttpUrl -> data.isHttpOrHttps
		is String -> data.startsWith("http://", ignoreCase = true) ||
			data.startsWith("https://", ignoreCase = true)

		else -> false
	}

	private fun createDelegate(): ImageProxyInterceptor? = when (val proxy = settings.imagesProxy) {
		-1 -> null
		0 -> WsrvNlProxyInterceptor()
		1 -> ZeroMsProxyInterceptor()
		else -> error("Unsupported images proxy $proxy")
	}
}
