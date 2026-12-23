package com.downloader.videodownload.alldownload.presentation.home

import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.viewModels
import com.downloader.videodownload.alldownload.R
import com.downloader.videodownload.alldownload.core.ads.AdsManager
import com.downloader.videodownload.alldownload.core.ads.RemoteConfigs
import com.downloader.videodownload.alldownload.core.base.BaseFragment
import com.downloader.videodownload.alldownload.core.ui.GlassCardDrawable
import com.downloader.videodownload.alldownload.core.utils.OrganicGuard
import com.downloader.videodownload.alldownload.core.utils.showSafely
import com.downloader.videodownload.alldownload.databinding.FragmentHomeBinding
import com.downloader.videodownload.alldownload.presentation.browser.URLDownloaderActivity
import com.downloader.videodownload.alldownload.presentation.browser.dialog.YoutubeNotSupportedBottomSheet
import com.downloader.videodownload.alldownload.presentation.downloaddetail.DownloadDetailActivity
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class HomeFragment : BaseFragment<FragmentHomeBinding>() {

    private val viewModel: HomeViewModel by viewModels()

    override fun inflateBinding(
        inflater: LayoutInflater,
        container: ViewGroup?
    ): FragmentHomeBinding {
        return FragmentHomeBinding.inflate(inflater, container, false)
    }

    override fun initViews() {
        applyGlassStyles()
        loadNativeHomeAd()

        // Feature buttons on Home trigger inter_home before navigating
        binding.layoutPasteInput.setOnClickListener {
            showInterHomeThen { ctx -> openUrlDownloader("", ctx) }
        }

        binding.btnPasteOrGo.setOnClickListener {
            showInterHomeThen { ctx -> openUrlDownloader("", ctx) }
        }

        binding.btnSiteFacebook.setOnClickListener {
            showInterHomeThen { ctx -> openDownloadDetail("Facebook", ctx) }
        }

        binding.btnSitePinterest.setOnClickListener {
            showInterHomeThen { ctx -> openDownloadDetail("Pinterest", ctx) }
        }

        binding.btnSiteInstagram.setOnClickListener {
            showInterHomeThen { ctx -> openDownloadDetail("Instagram", ctx) }
        }

        binding.btnSiteTiktok.setOnClickListener {
            showInterHomeThen { ctx -> openDownloadDetail("TikTok", ctx) }
        }

        binding.btnSiteTwitter.setOnClickListener {
            showInterHomeThen { ctx -> openDownloadDetail("Twitter", ctx) }
        }
    }

    private fun applyGlassStyles() {
        binding.layoutPasteInput.applyGlassBackground(isPill = true)
        listOf(
            binding.btnSiteInstagram,
            binding.btnSiteTwitter,
            binding.btnSiteTiktok,
            binding.btnSiteFacebook,
            binding.btnSitePinterest
        ).forEach { it.applyGlassBackground(cornerRadiusDp = 12f) }
    }

    private fun View.applyGlassBackground(cornerRadiusDp: Float = 12f, isPill: Boolean = false) {
        val content = GlassCardDrawable(context, cornerRadiusDp = cornerRadiusDp, isPill = isPill)
        val mask = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(Color.WHITE)
            cornerRadius = if (isPill) {
                999f * resources.displayMetrics.density
            } else {
                cornerRadiusDp * resources.displayMetrics.density
            }
        }
        background = RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), content, mask)
    }

    private fun loadNativeHomeAd() {
        val act = activity ?: return
        val b = bindingOrNull ?: return
        AdsManager.loadAndShowNative(
            activity = act,
            container = b.flNativeHome,
            placementKey = "native_home",
            adUnitId = getString(R.string.native_home),
            isEnabled = RemoteConfigs.native_home,
            layoutRes = R.layout.layout_native_small_home
        )
    }

    private fun showInterHomeThen(action: (Context) -> Unit) {
        val act = activity ?: run {
            context?.let { action(it) }
            return
        }
        AdsManager.showInterHome(act) {
            val safeCtx = context ?: act.takeIf { !it.isFinishing && !it.isDestroyed } ?: return@showInterHome
            action(safeCtx)
        }
    }

    private fun openDownloadDetail(platform: String, ctx: Context? = context) {
        val safeContext = ctx ?: context ?: activity ?: return
        val intent = Intent(safeContext, DownloadDetailActivity::class.java).apply {
            putExtra(DownloadDetailActivity.EXTRA_PLATFORM, platform)
        }
        safeContext.startActivity(intent)
    }

    private fun openUrlDownloader(url: String, ctx: Context? = context) {
        val safeContext = ctx ?: context ?: activity ?: return
        if (url.isNotEmpty() && OrganicGuard.isSensitiveContent(url, safeContext)) {
            Toast.makeText(safeContext, R.string.restricted_website_content, Toast.LENGTH_SHORT).show()
            return
        }
        val intent = Intent(safeContext, URLDownloaderActivity::class.java).apply {
            putExtra(URLDownloaderActivity.EXTRA_URL, url)
        }
        safeContext.startActivity(intent)
    }

    override fun observeData() {
        collectLifecycleFlow(viewModel.uiEffect) { effect ->
            when (effect) {
                is HomeEffect.NavigateToBrowser -> {
                    openUrlDownloader(effect.url)
                }
                is HomeEffect.ShowYoutubeBlockedDialog -> {
                    if (isAdded) {
                        val sheet = YoutubeNotSupportedBottomSheet()
                        sheet.showSafely(childFragmentManager, "YoutubeNotSupported")
                    }
                }
                is HomeEffect.ShowToast -> {
                    context?.let {
                        Toast.makeText(it, effect.messageResId, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }
}
