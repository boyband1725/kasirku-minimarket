package id.kasirku.minimarket

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import android.graphics.Color
import androidx.core.view.WindowCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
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

        // Draw edge-to-edge, then apply system-bar/keyboard insets directly to the WebView.
        // This prevents the page header and bottom catalog from sitting underneath Android bars.
        WindowCompat.setDecorFitsSystemWindows(window, false)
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

                // Layout khusus APK Android. Website di browser tidak terpengaruh
                // karena CSS ini hanya disuntikkan ke WebView aplikasi.
                if (url.contains("seamartstore.id")) {
                    val androidOnlyCss = """
                        (function () {
                          if (document.getElementById('seamart-android-only-responsive')) return;
                          var style = document.createElement('style');
                          style.id = 'seamart-android-only-responsive';
                          style.textContent = `
                            @media screen and (max-width: 600px) {
                              html, body {
                                width: 100% !important;
                                max-width: 100% !important;
                                overflow-x: hidden !important;
                                -webkit-text-size-adjust: 100%;
                              }
                              main {
                                width: 100% !important;
                                max-width: 100% !important;
                                box-sizing: border-box !important;
                                padding-left: 10px !important;
                                padding-right: 10px !important;
                                padding-bottom: calc(88px + env(safe-area-inset-bottom, 0px)) !important;
                              }
                              #cashierPage, #cashierPage * {
                                box-sizing: border-box;
                              }
                              #cashierPage .cashier-layout {
                                display: flex !important;
                                flex-direction: column !important;
                                width: 100% !important;
                                max-width: 100% !important;
                                height: auto !important;
                                min-height: 0 !important;
                                max-height: none !important;
                                overflow: visible !important;
                                gap: 10px !important;
                              }
                              #cashierPage .cashier-layout > aside.panel,
                              #cashierPage .cashier-layout > .panel:first-child {
                                width: 100% !important;
                                min-width: 0 !important;
                                height: auto !important;
                                max-height: none !important;
                                overflow: visible !important;
                                padding: 10px !important;
                                border-radius: 12px !important;
                              }
                              #cashierPage .cashier-layout > .panel:first-child .product-grid,
                              #cashierPage .product-grid {
                                display: grid !important;
                                grid-template-columns: repeat(2, minmax(0, 1fr)) !important;
                                gap: 8px !important;
                                width: 100% !important;
                              }
                              #cashierPage .product {
                                min-width: 0 !important;
                                min-height: 0 !important;
                                padding: 8px !important;
                                border-radius: 11px !important;
                                overflow: hidden !important;
                              }
                              #cashierPage .product img,
                              #cashierPage .product picture,
                              #cashierPage .product-image,
                              #cashierPage .product-photo {
                                display: block;
                                width: 100% !important;
                                max-width: 100% !important;
                                height: 112px !important;
                                max-height: 112px !important;
                                object-fit: contain !important;
                                margin: 0 auto 7px !important;
                              }
                              #cashierPage .product-name {
                                display: -webkit-box !important;
                                -webkit-box-orient: vertical !important;
                                -webkit-line-clamp: 2 !important;
                                overflow: hidden !important;
                                overflow-wrap: anywhere !important;
                                font-size: 12px !important;
                                line-height: 1.3 !important;
                                min-height: 31px !important;
                                margin-bottom: 5px !important;
                              }
                              #cashierPage .product-price {
                                font-size: 12px !important;
                                line-height: 1.25 !important;
                              }
                              #cashierPage .product-stock {
                                font-size: 10px !important;
                                margin-top: 4px !important;
                              }
                              #cashierPage .product button,
                              #cashierPage .product .btn {
                                min-height: 34px !important;
                              }
                              #cashierPage .search {
                                width: 100% !important;
                                min-width: 0 !important;
                                min-height: 44px !important;
                                font-size: 14px !important;
                              }
                              #cashierPage .category-toolbar {
                                gap: 8px !important;
                                flex-wrap: wrap !important;
                              }
                              #cashierPage .category-row {
                                gap: 6px !important;
                                flex-wrap: wrap !important;
                              }
                              #cashierPage .cashier-layout > aside .cart-list {
                                min-height: 70px !important;
                                max-height: 210px !important;
                                overflow-y: auto !important;
                                -webkit-overflow-scrolling: touch !important;
                              }
                              #cashierPage .page-title {
                                flex-wrap: wrap !important;
                                gap: 8px !important;
                              }
                              #cashierPage .page-title h1 {
                                font-size: 19px !important;
                                line-height: 1.25 !important;
                              }
                              #cashierPage .page-title .btn {
                                min-height: 36px !important;
                                padding: 7px 10px !important;
                                font-size: 11px !important;
                              }
                              .modal-backdrop {
                                padding: 10px !important;
                                align-items: center !important;
                              }
                              .modal {
                                width: 100% !important;
                                max-width: 520px !important;
                                max-height: calc(100dvh - 24px) !important;
                                overflow-y: auto !important;
                                -webkit-overflow-scrolling: touch !important;
                              }
                              .table-wrap, .table-responsive, .report-table-wrap {
                                max-width: 100% !important;
                                overflow-x: auto !important;
                                -webkit-overflow-scrolling: touch !important;
                              }
                            }
                            @media screen and (max-width: 380px) {
                              #cashierPage .product img,
                              #cashierPage .product-image,
                              #cashierPage .product-photo {
                                height: 96px !important;
                                max-height: 96px !important;
                              }
                              #cashierPage .product { padding: 7px !important; }
                              #cashierPage .product-name { font-size: 11px !important; }
                            }
                          `;
                          document.head.appendChild(style);
                        })();
                    """.trimIndent()
                    view.evaluateJavascript(androidOnlyCss, null)
                }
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

        // Keep the WebView content inside the real usable screen area on Android.
        // Include display cutouts and the keyboard so the top header/bottom content remain visible.
        ViewCompat.setOnApplyWindowInsetsListener(webView) { view, insets ->
            val safeArea = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            val keyboard = insets.getInsets(WindowInsetsCompat.Type.ime())
            view.setPadding(
                safeArea.left,
                safeArea.top,
                safeArea.right,
                maxOf(safeArea.bottom, keyboard.bottom)
            )
            insets
        }
        ViewCompat.requestApplyInsets(webView)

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