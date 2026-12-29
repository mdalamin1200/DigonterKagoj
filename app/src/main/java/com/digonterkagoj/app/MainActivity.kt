package com.digonterkagoj.app

import android.Manifest
import android.animation.Animator
import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.app.Dialog
import android.app.DownloadManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.digonterkagoj.app.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val handler = Handler(Looper.getMainLooper())

    private var splashTimeUp = false
    private var pageReady = false
    private var splashVisible = true
    private var offlineShown = false

    private val splashAnimators = mutableListOf<Animator>()
    private val offlineAnimators = mutableListOf<Animator>()

    private var exitDialog: Dialog? = null
    private var pendingDownload: PendingDownload? = null
    private var fileCallback: ValueCallback<Array<Uri>>? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    private data class PendingDownload(
        val url: String,
        val userAgent: String,
        val contentDisposition: String?,
        val mimeType: String?
    )

    // ফাইল আপলোডের চুজার
    private val fileChooserLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val uris = WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
            fileCallback?.onReceiveValue(uris)
            fileCallback = null
        }

    // Android 9 এবং তার নিচে ডাউনলোডের স্টোরেজ অনুমতি
    private val storagePermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            val pending = pendingDownload
            pendingDownload = null
            if (pending != null) {
                if (granted) startDownload(pending)
                else toast("ডাউনলোডের জন্য স্টোরেজ অনুমতি প্রয়োজন")
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupWebView()
        setupSplash()
        setupOffline()
        setupBackHandling()

        val restored = savedInstanceState?.let { binding.webView.restoreState(it) } != null
        if (restored) {
            // আগের অবস্থা ফিরে এসেছে, স্প্ল্যাশ দেখানোর দরকার নেই
            hideSplashNow()
        } else {
            startInitialLoad(intent?.data)
        }
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        setIntent(intent)
        val uri = intent?.data ?: return
        if (UrlRouter.isInternal(uri)) {
            hideOffline()
            binding.webView.loadUrl(uri.toString())
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        binding.webView.saveState(outState)
    }

    override fun onStart() {
        super.onStart()
        registerNetworkWatcher()
    }

    override fun onStop() {
        unregisterNetworkWatcher()
        super.onStop()
    }

    override fun onPause() {
        super.onPause()
        binding.webView.onPause()
    }

    override fun onResume() {
        super.onResume()
        binding.webView.onResume()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        splashAnimators.forEach { it.cancel() }
        offlineAnimators.forEach { it.cancel() }
        exitDialog?.dismiss()
        binding.webView.destroy()
        super.onDestroy()
    }

    // ---------------------------------------------------------------
    // নেটওয়ার্ক পরিবর্তন শোনা
    // ---------------------------------------------------------------

    // নেট বন্ধ হলে সাথে সাথে অফলাইন স্ক্রিন দেখাবে, কোথাও ক্লিক করতে হবে না
    private fun registerNetworkWatcher() {
        if (networkCallback != null) return
        val cm = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onLost(network: Network) {
                handler.post {
                    // অন্য নেট (যেমন মোবাইল ডেটা) চালু থাকলে অফলাইন দেখাবে না
                    if (!isOnline()) showOffline()
                }
            }
        }
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        cm.registerNetworkCallback(request, callback)
        networkCallback = callback
    }

    private fun unregisterNetworkWatcher() {
        val cm = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
        networkCallback?.let { runCatching { cm.unregisterNetworkCallback(it) } }
        networkCallback = null
    }

    // ---------------------------------------------------------------
    // WebView সেটআপ
    // ---------------------------------------------------------------

    private fun setupWebView() {
        val webView = binding.webView
        webView.setBackgroundColor(Color.WHITE)

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            loadWithOverviewMode = true      // পেজ স্ক্রিনে ফিট হবে
            useWideViewPort = true
            setSupportZoom(false)
            builtInZoomControls = false
            displayZoomControls = false
            mediaPlaybackRequiresUserGesture = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            cacheMode = WebSettings.LOAD_DEFAULT
            userAgentString = "$userAgentString DigonterKagojApp/1.0"
        }

        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(webView, true)
        }

        webView.webViewClient = AppWebViewClient()
        webView.webChromeClient = AppChromeClient()

        // ডাউনলোড লিংক এলে Android DownloadManager-এ যাবে
        webView.setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
            onDownloadRequested(PendingDownload(url, userAgent, contentDisposition, mimeType))
        }
    }

    private inner class AppWebViewClient : WebViewClient() {

        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
            val uri = request?.url ?: return false
            // true ফেরত দিলে WebView লোড করবে না, আমরা বাইরে খুলে দিয়েছি
            return UrlRouter.openOutside(this@MainActivity, uri)
        }

        override fun onPageFinished(view: WebView?, url: String?) {
            super.onPageFinished(view, url)
            if (offlineShown) return
            pageReady = true
            tryHideSplash()
        }

        override fun onReceivedError(
            view: WebView?,
            request: WebResourceRequest?,
            error: WebResourceError?
        ) {
            super.onReceivedError(view, request, error)
            // শুধু মূল পেজের এরর হলে অফলাইন স্ক্রিন দেখাব, ছবি বা স্ক্রিপ্টের এরর নয়
            if (request?.isForMainFrame == true) showOffline()
        }
    }

    private inner class AppChromeClient : WebChromeClient() {

        // target="_blank" লিংক: নতুন উইন্ডো না খুলে এখানেই রুট করা
        override fun onCreateWindow(
            view: WebView?,
            isDialog: Boolean,
            isUserGesture: Boolean,
            resultMsg: Message?
        ): Boolean {
            val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
            val temp = WebView(this@MainActivity)
            temp.webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(v: WebView?, request: WebResourceRequest?): Boolean {
                    val uri = request?.url ?: return true
                    if (UrlRouter.isInternal(uri)) {
                        binding.webView.loadUrl(uri.toString())
                    } else {
                        UrlRouter.openOutside(this@MainActivity, uri)
                    }
                    handler.post { temp.destroy() }
                    return true
                }
            }
            transport.webView = temp
            resultMsg?.sendToTarget()
            return true
        }

        // ফর্মে ফাইল আপলোড
        override fun onShowFileChooser(
            webView: WebView?,
            filePathCallback: ValueCallback<Array<Uri>>?,
            fileChooserParams: FileChooserParams?
        ): Boolean {
            fileCallback?.onReceiveValue(null)
            fileCallback = null

            val intent: Intent = try {
                fileChooserParams?.createIntent() ?: return false
            } catch (e: Exception) {
                return false
            }

            fileCallback = filePathCallback
            return try {
                fileChooserLauncher.launch(intent)
                true
            } catch (e: Exception) {
                fileCallback = null
                false
            }
        }
    }

    // ---------------------------------------------------------------
    // লোড শুরু, স্প্ল্যাশ ও অফলাইন
    // ---------------------------------------------------------------

    private fun startInitialLoad(incoming: Uri?) {
        handler.postDelayed({
            splashTimeUp = true
            tryHideSplash()
        }, AppConfig.MIN_SPLASH_MS)

        if (!isOnline()) {
            showOffline()
            return
        }

        val target = incoming?.takeIf { UrlRouter.isInternal(it) }?.toString()
            ?: AppConfig.HOME_URL
        binding.webView.loadUrl(target)
    }

    private fun setupSplash() {
        AppFonts.apply(binding.splashTagline, this, 800)

        binding.splashLogo.apply {
            alpha = 0f
            scaleX = 0.9f
            scaleY = 0.9f
            translationY = 40f
            animate()
                .alpha(1f).scaleX(1f).scaleY(1f).translationY(0f)
                .setStartDelay(150L)
                .setDuration(900L)
                .setInterpolator(DecelerateInterpolator(1.5f))
                .start()
        }

        binding.splashDivider.apply {
            pivotX = 0f
            scaleX = 0f
            animate().scaleX(1f).setStartDelay(900L).setDuration(700L).start()
        }

        binding.splashTagline.apply {
            alpha = 0f
            translationY = 24f
            animate().alpha(1f).translationY(0f).setStartDelay(1100L).setDuration(800L).start()
        }

        // তিনটি বিন্দুর পালাক্রমিক পালস
        listOf(binding.splashDot1, binding.splashDot2, binding.splashDot3)
            .forEachIndexed { index, dot ->
                val anim = ObjectAnimator.ofPropertyValuesHolder(
                    dot,
                    PropertyValuesHolder.ofFloat(View.SCALE_X, 0.6f, 1.2f, 0.6f),
                    PropertyValuesHolder.ofFloat(View.SCALE_Y, 0.6f, 1.2f, 0.6f),
                    PropertyValuesHolder.ofFloat(View.ALPHA, 0.3f, 1f, 0.3f)
                ).apply {
                    duration = 1100L
                    repeatCount = ValueAnimator.INFINITE
                    startDelay = index * 160L
                }
                anim.start()
                splashAnimators += anim
            }
    }

    private fun tryHideSplash() {
        if (!splashTimeUp || !pageReady || !splashVisible || offlineShown) return
        splashVisible = false
        binding.splashOverlay.animate()
            .alpha(0f)
            .setDuration(450L)
            .withEndAction { hideSplashNow() }
            .start()
    }

    private fun hideSplashNow() {
        splashVisible = false
        splashAnimators.forEach { it.cancel() }
        splashAnimators.clear()
        binding.splashOverlay.visibility = View.GONE
    }

    private fun setupOffline() {
        AppFonts.apply(binding.offlineTitle, this, 800)
        AppFonts.apply(binding.offlineSubtitle, this, 700)
        AppFonts.apply(binding.retryButton, this, 700)
        binding.retryButton.setOnClickListener { retryLoad() }
    }

    private fun showOffline() {
        if (offlineShown) return
        offlineShown = true
        binding.webView.stopLoading()

        // স্প্ল্যাশ থাকলে সরিয়ে দিই, অফলাইন স্ক্রিন দেখাই
        splashVisible = false
        splashAnimators.forEach { it.cancel() }
        splashAnimators.clear()
        binding.splashOverlay.visibility = View.GONE

        binding.offlineOverlay.apply {
            alpha = 0f
            visibility = View.VISIBLE
            animate().alpha(1f).setDuration(400L).start()
        }
        startOfflineAnimations()
    }

    private fun hideOffline() {
        if (!offlineShown) return
        offlineShown = false
        stopOfflineAnimations()
        binding.offlineOverlay.visibility = View.GONE
    }

    private fun startOfflineAnimations() {
        stopOfflineAnimations()

        // দুটি রিং বড় হয়ে মিলিয়ে যায়
        listOf(binding.ringOuter, binding.ringInner).forEachIndexed { index, ring ->
            val anim = ObjectAnimator.ofPropertyValuesHolder(
                ring,
                PropertyValuesHolder.ofFloat(View.SCALE_X, 0.6f, 1.2f),
                PropertyValuesHolder.ofFloat(View.SCALE_Y, 0.6f, 1.2f),
                PropertyValuesHolder.ofFloat(View.ALPHA, 0.8f, 0f)
            ).apply {
                duration = 1800L
                repeatCount = ValueAnimator.INFINITE
                startDelay = index * 600L
            }
            anim.start()
            offlineAnimators += anim
        }

        // ওয়াইফাই আইকন ভেসে ওঠানামা করে
        val float = ObjectAnimator.ofFloat(binding.wifiIcon, View.TRANSLATION_Y, 0f, -10f, 0f).apply {
            duration = 2000L
            repeatCount = ValueAnimator.INFINITE
        }
        float.start()
        offlineAnimators += float
    }

    private fun stopOfflineAnimations() {
        offlineAnimators.forEach { it.cancel() }
        offlineAnimators.clear()
    }

    private fun retryLoad() {
        if (!isOnline()) {
            ObjectAnimator.ofFloat(binding.retryButton, View.TRANSLATION_X, 0f, 18f, -18f, 12f, -12f, 0f)
                .setDuration(500L)
                .start()
            toast("ইন্টারনেট সংযোগ নেই")
            return
        }

        hideOffline()
        pageReady = false
        splashTimeUp = false
        splashVisible = true
        binding.splashOverlay.apply {
            alpha = 1f
            visibility = View.VISIBLE
        }
        handler.postDelayed({
            splashTimeUp = true
            tryHideSplash()
        }, AppConfig.MIN_SPLASH_MS)

        val webView = binding.webView
        if (webView.url == null) webView.loadUrl(AppConfig.HOME_URL) else webView.reload()
    }

    // ---------------------------------------------------------------
    // ব্যাক বাটন ও এক্সিট পপআপ
    // ---------------------------------------------------------------

    private fun setupBackHandling() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val webView = binding.webView
                if (!offlineShown && webView.canGoBack()) {
                    webView.goBack()
                } else {
                    showExitDialog()
                }
            }
        })
    }

    private fun showExitDialog() {
        if (exitDialog?.isShowing == true) return

        val view = layoutInflater.inflate(R.layout.dialog_exit, null)
        val card = view.findViewById<View>(R.id.exitCard)

        AppFonts.apply(view.findViewById(R.id.exitTitle), this, 800)
        AppFonts.apply(view.findViewById(R.id.exitMessage), this, 700)
        AppFonts.apply(view.findViewById(R.id.btnStay), this, 700)
        AppFonts.apply(view.findViewById(R.id.btnExit), this, 700)

        val dialog = Dialog(this, android.R.style.Theme_Translucent_NoTitleBar)
        dialog.setContentView(view)
        dialog.setCancelable(true)
        dialog.window?.apply {
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            setDimAmount(0.55f)
        }

        // বাইরে ট্যাপ করলে বন্ধ হবে, কার্ডে ট্যাপ করলে বন্ধ হবে না
        view.setOnClickListener { dialog.dismiss() }
        card.setOnClickListener { }

        view.findViewById<View>(R.id.btnStay).setOnClickListener { dialog.dismiss() }
        view.findViewById<View>(R.id.btnExit).setOnClickListener {
            dialog.dismiss()
            finishAffinity()
        }

        card.scaleX = 0.8f
        card.scaleY = 0.8f
        card.alpha = 0f
        dialog.setOnShowListener {
            card.animate()
                .scaleX(1f).scaleY(1f).alpha(1f)
                .setDuration(320L)
                .setInterpolator(OvershootInterpolator(1.1f))
                .start()
        }
        dialog.setOnDismissListener { exitDialog = null }

        exitDialog = dialog
        dialog.show()
    }

    // ---------------------------------------------------------------
    // ডাউনলোড
    // ---------------------------------------------------------------

    private fun onDownloadRequested(download: PendingDownload) {
        if (download.url.startsWith("blob:")) {
            toast("এই ফাইলটি সরাসরি ডাউনলোড করা যাচ্ছে না")
            return
        }

        val needsStoragePermission =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
                PackageManager.PERMISSION_GRANTED

        if (needsStoragePermission) {
            pendingDownload = download
            storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            startDownload(download)
        }
    }

    private fun startDownload(download: PendingDownload) {
        val fileName = URLUtil.guessFileName(download.url, download.contentDisposition, download.mimeType)
            .replace(Regex("[\\\\/:*?\"<>|]"), "_")

        try {
            val request = DownloadManager.Request(Uri.parse(download.url))
                .setTitle(fileName)
                .setDescription("ডাউনলোড হচ্ছে…")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)

            if (!download.userAgent.isNullOrBlank()) {
                request.addRequestHeader("User-Agent", download.userAgent)
            }
            if (!download.mimeType.isNullOrBlank()) {
                request.setMimeType(download.mimeType)
            }

            // লগইন করা সেশনের কুকি পাঠাই, যাতে সুরক্ষিত ফাইলও ডাউনলোড হয়
            CookieManager.getInstance().getCookie(download.url)?.let {
                request.addRequestHeader("Cookie", it)
            }

            val manager = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
            manager.enqueue(request)
            toast("ডাউনলোড শুরু হয়েছে: $fileName")
        } catch (e: Exception) {
            // DownloadManager না পারলে ফাইলটি ব্রাউজারে খুলুন
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(download.url)))
            } catch (e2: Exception) {
                toast("ডাউনলোড শুরু করা যায়নি")
            }
        }
    }

    // ---------------------------------------------------------------
    // সাহায্যকারী ফাংশন
    // ---------------------------------------------------------------

    private fun isOnline(): Boolean {
        val cm = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}
