package com.downloader.videodownload.alldownload.presentation.browser

import android.graphics.Bitmap
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import com.downloader.videodownload.alldownload.core.utils.OrganicGuard
import com.downloader.videodownload.alldownload.core.utils.YoutubeGuard
import com.downloader.videodownload.alldownload.domain.model.VideoQuality

class CustomWebViewClient(
    private val onPageStarted: (String) -> Unit,
    private val onPageFinished: (String) -> Unit,
    private val onYoutubeBlocked: () -> Unit,
    private val onSensitiveBlocked: () -> Unit = {},
    private val onMediaDetected: (VideoQuality, String) -> Unit
) : WebViewClient() {

    private val mediaExtensions = listOf(
        ".mp4", ".mkv", ".webm", ".mov", ".avi", ".m3u8", ".ts", ".mpd"
    )

    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
        val url = request?.url?.toString().orEmpty()
        if (YoutubeGuard.isYoutubeUrl(url)) {
            onYoutubeBlocked()
            return true
        }
        val ctx = view?.context
        if (ctx != null && OrganicGuard.isSensitiveContent(url, ctx)) {
            onSensitiveBlocked()
            return true
        }
        return false
    }

    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
        super.onPageStarted(view, url, favicon)
        if (url != null) {
            val ctx = view?.context
            if (ctx != null && OrganicGuard.isSensitiveContent(url, ctx)) {
                view.stopLoading()
                onSensitiveBlocked()
                if (view.canGoBack()) {
                    view.goBack()
                } else {
                    view.loadUrl("about:blank")
                }
                return
            }
            onPageStarted(url)
        }
    }

    override fun onPageFinished(view: WebView?, url: String?) {
        super.onPageFinished(view, url)
        url?.let { onPageFinished(it) }
    }

    override fun shouldInterceptRequest(
        view: WebView?,
        request: WebResourceRequest?
    ): WebResourceResponse? {
        val url = request?.url?.toString() ?: return super.shouldInterceptRequest(view, request)

        val isVideoUrl = mediaExtensions.any { url.contains(it, ignoreCase = true) } &&
                !url.contains("audio", ignoreCase = true) &&
                !url.contains("acodec", ignoreCase = true)
        val ctx = view?.context
        val isSensitive = ctx != null && OrganicGuard.isSensitiveContent(url, ctx)
        if (isVideoUrl && !YoutubeGuard.isYoutubeUrl(url) && !isSensitive) {
            val quality = VideoQuality(
                resolution = "Auto / Original",
                downloadUrl = url,
                estimatedSizeBytes = 0L,
                format = if (url.contains(".m3u8")) "m3u8" else "mp4"
            )
            val pageTitle = view?.title.orEmpty().ifEmpty { "Downloaded Video" }
            onMediaDetected(quality, pageTitle)
        }

        return super.shouldInterceptRequest(view, request)
    }
}
