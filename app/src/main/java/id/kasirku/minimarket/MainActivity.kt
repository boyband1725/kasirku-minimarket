package id.kasirku.minimarket

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import android.graphics.Color
import androidx.core.view.WindowCompat
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback

class MainActivity : ComponentActivity() {
    private var uploadCallback: ValueCallback<Array<Uri>>? = null
    private var appWebView: WebView? = null
    private val filePickerRequest = 7102

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Let the WebView viewport resize when the Android keyboard opens.
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)

        // Let Android resize the WebView viewport when the soft keyboard appears.
        // Edge-to-edge mode can prevent adjustResize from shrinking the WebView on some devices.
        WindowCompat.setDecorFitsSystemWindows(window, true)
        window.statusBarColor = Color.rgb(13, 91, 155)
        window.navigationBarColor = Color.rgb(245, 248, 251)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = true
        }

        val webView = WebView(this)
        appWebView = webView
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            allowFileAccess = false
            allowContentAccess = true
            javaScriptCanOpenWindowsAutomatically = true
            setSupportMultipleWindows(false)
            loadsImagesAutomatically = true
            loadWithOverviewMode = true
            useWideViewPort = true
            // Always fetch the latest cashier page so web fixes also appear in the Android app.
            cacheMode = android.webkit.WebSettings.LOAD_NO_CACHE
            builtInZoomControls = false
            displayZoomControls = false
        }
        webView.isVerticalScrollBarEnabled = true
        webView.clipToPadding = true
        webView.isFocusable = true
        webView.isFocusableInTouchMode = true
        webView.isHorizontalScrollBarEnabled = false
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String) {
                super.onPageFinished(view, url)
                // Scroll the active login field above the Android keyboard.
                val keyboardFix = """
                    (function() {
                      if (window.__seaMartKeyboardFix) return;
                      window.__seaMartKeyboardFix = true;
                      function reveal(el) {
                        if (!el || !/INPUT|TEXTAREA|SELECT/.test(el.tagName)) return;
                        setTimeout(function() {
                          try { el.scrollIntoView({behavior:'smooth', block:'center', inline:'nearest'}); }
                          catch (_) { el.scrollIntoView(true); }
                        }, 180);
                      }
                      document.addEventListener('focusin', function(e) { reveal(e.target); }, true);
                      if (window.visualViewport) {
                        window.visualViewport.addEventListener('resize', function() { reveal(document.activeElement); });
                      }
                    })();
                """.trimIndent()
                view.evaluateJavascript(keyboardFix, null)
            }
        }
        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                view: WebView,
                filePathCallback: ValueCallback<Array<Uri>>,
                fileChooserParams: FileChooserParams
            ): Boolean {
                uploadCallback?.onReceiveValue(null)
                uploadCallback = filePathCallback
                return try {
                    val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "*/*"
                    }
                    startActivityForResult(
                        Intent.createChooser(intent, "Pilih file SeaMart"),
                        filePickerRequest
                    )
                    true
                } catch (e: Exception) {
                    uploadCallback?.onReceiveValue(null)
                    uploadCallback = null
                    false
                }
            }
        }

        setContentView(webView)

        // Buka halaman kasir SeaMart POS, bukan halaman toko online.
        webView.loadUrl("https://seamartstore.id/kasir")

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (webView.canGoBack()) webView.goBack() else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })
    }

    @Deprecated("Deprecated in Android API; retained for WebView file chooser compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == filePickerRequest) {
            val result = if (resultCode == Activity.RESULT_OK && data?.data != null) {
                arrayOf(data.data!!)
            } else null
            uploadCallback?.onReceiveValue(result)
            uploadCallback = null
        }
    }

    override fun onDestroy() {
        uploadCallback?.onReceiveValue(null)
        uploadCallback = null
        appWebView?.apply {
            stopLoading()
            loadUrl("about:blank")
            removeAllViews()
            destroy()
        }
        appWebView = null
        super.onDestroy()
    }
}