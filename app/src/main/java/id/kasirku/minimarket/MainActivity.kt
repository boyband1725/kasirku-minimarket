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

                            /* Dashboard + header khusus APK Android; tidak mengubah website PC/browser. */
                            @media screen and (max-width: 600px) {
                              html, body {
                                min-height: 100% !important;
                                overflow-x: hidden !important;
                              }
                              body { padding-bottom: 0 !important; }
                              .topbar {
                                display: flex !important;
                                flex-wrap: nowrap !important;
                                align-items: center !important;
                                justify-content: space-between !important;
                                gap: 4px !important;
                                width: 100% !important;
                                min-width: 0 !important;
                                min-height: 58px !important;
                                height: auto !important;
                                padding: 7px 7px !important;
                                overflow: visible !important;
                              }
                              .topbar-left {
                                display: flex !important;
                                flex: 0 1 auto !important;
                                min-width: 0 !important;
                                gap: 4px !important;
                              }
                              .topbar-left .mobile-menu-btn {
                                flex: 0 1 auto !important;
                                width: auto !important;
                                min-width: 76px !important;
                                max-width: 104px !important;
                                height: 40px !important;
                                min-height: 40px !important;
                                padding: 0 9px !important;
                                border-radius: 10px !important;
                                font-size: 11px !important;
                                white-space: nowrap !important;
                              }
                              .topbar .user {
                                display: flex !important;
                                flex: 1 1 auto !important;
                                min-width: 0 !important;
                                width: auto !important;
                                justify-content: flex-end !important;
                                align-items: center !important;
                                flex-wrap: nowrap !important;
                                gap: 4px !important;
                                overflow: visible !important;
                              }
                              .topbar .user #seamartRefreshBtn,
                              .topbar .user .sm-order-notify-btn,
                              .topbar .user #shiftAction,
                              .topbar .user #mobileCartTrigger {
                                flex: 0 0 38px !important;
                                width: 38px !important;
                                min-width: 38px !important;
                                max-width: 38px !important;
                                height: 40px !important;
                                min-height: 40px !important;
                                padding: 0 !important;
                                display: inline-flex !important;
                                align-items: center !important;
                                justify-content: center !important;
                                border-radius: 10px !important;
                                font-size: 0 !important;
                                line-height: 1 !important;
                                white-space: nowrap !important;
                              }
                              .topbar .user #seamartRefreshBtn::first-letter,
                              .topbar .user .sm-order-notify-btn span,
                              .topbar .user #mobileCartTrigger span {
                                font-size: 19px !important;
                              }
                              .topbar .user #shiftAction {
                                flex-basis: 70px !important;
                                width: 70px !important;
                                min-width: 70px !important;
                                max-width: 70px !important;
                                padding: 0 4px !important;
                                font-size: 9px !important;
                                white-space: normal !important;
                                text-align: center !important;
                              }
                              .topbar .user #mobileCartTrigger b {
                                position: absolute !important;
                                top: -4px !important;
                                right: -3px !important;
                                min-width: 15px !important;
                                height: 15px !important;
                                padding: 0 3px !important;
                                border-radius: 20px !important;
                                font-size: 9px !important;
                                line-height: 15px !important;
                              }
                              .topbar .user #mobileCartTrigger { position: relative !important; }
                              .topbar .user #seamartRefreshStatus,
                              .topbar .user #sessionUser,
                              .topbar .user #sessionAvatar,
                              .topbar .user button[onclick="accountSettings()"],
                              .topbar .user button[onclick="logout()"] {
                                display: none !important;
                              }
                              main.main {
                                width: 100% !important;
                                min-width: 0 !important;
                                max-width: 100% !important;
                                padding-bottom: 0 !important;
                                overflow-x: hidden !important;
                              }
                              #view {
                                width: 100% !important;
                                min-width: 0 !important;
                                max-width: 100% !important;
                                padding: 16px 12px calc(118px + env(safe-area-inset-bottom, 0px)) !important;
                                overflow: visible !important;
                              }
                              #view .pagehead {
                                display: flex !important;
                                align-items: flex-start !important;
                                flex-direction: column !important;
                                gap: 9px !important;
                                margin: 0 0 16px !important;
                                width: 100% !important;
                              }
                              #view .pagehead h1 {
                                font-size: 23px !important;
                                line-height: 1.2 !important;
                                overflow-wrap: anywhere !important;
                              }
                              #view .pagehead .toolbar {
                                display: flex !important;
                                width: 100% !important;
                                align-items: center !important;
                                flex-wrap: wrap !important;
                                gap: 8px !important;
                                margin: 0 !important;
                              }
                              #view .pagehead .toolbar .pill {
                                max-width: 100% !important;
                                overflow-wrap: anywhere !important;
                              }
                              #view .pagehead .toolbar .btn-primary {
                                flex: 1 1 150px !important;
                                min-height: 42px !important;
                              }
                              #view .cards {
                                display: grid !important;
                                grid-template-columns: repeat(2, minmax(0, 1fr)) !important;
                                gap: 9px !important;
                                width: 100% !important;
                                margin-bottom: 12px !important;
                              }
                              #view .stat {
                                min-width: 0 !important;
                                min-height: 132px !important;
                                padding: 13px !important;
                                border-radius: 18px !important;
                                overflow: hidden !important;
                              }
                              #view .stat-top {
                                align-items: flex-start !important;
                                gap: 5px !important;
                                font-size: 12px !important;
                                line-height: 1.3 !important;
                                overflow-wrap: anywhere !important;
                              }
                              #view .stat strong {
                                display: block !important;
                                margin-top: 10px !important;
                                font-size: clamp(18px, 5vw, 23px) !important;
                                line-height: 1.2 !important;
                                overflow-wrap: anywhere !important;
                                word-break: break-word !important;
                              }
                              #view .stat small {
                                display: block !important;
                                margin-top: 6px !important;
                                font-size: 11px !important;
                                line-height: 1.3 !important;
                                overflow-wrap: anywhere !important;
                              }
                              #view .grid2 {
                                display: grid !important;
                                grid-template-columns: minmax(0, 1fr) !important;
                                gap: 12px !important;
                                width: 100% !important;
                                margin-top: 12px !important;
                              }
                              #view .grid2 > .panel {
                                min-width: 0 !important;
                                width: 100% !important;
                                padding: 14px !important;
                                border-radius: 16px !important;
                                overflow: hidden !important;
                              }
                              #view .grid2 > .panel h3 {
                                font-size: 15px !important;
                                line-height: 1.35 !important;
                              }
                              #view .tablewrap {
                                max-width: 100% !important;
                                overflow-x: auto !important;
                                -webkit-overflow-scrolling: touch !important;
                              }
                            }

                            /* SeaMart Android dashboard: blue-and-white theme, isolated to APK WebView. */
                            @media screen and (max-width: 600px) {
                              .topbar {
                                background: linear-gradient(110deg, #063b91 0%, #0757c8 58%, #0876df 100%) !important;
                                color: #fff !important;
                                border: 0 !important;
                                box-shadow: 0 5px 18px #0646a52b !important;
                                min-height: 64px !important;
                                padding: 8px 10px !important;
                              }
                              .topbar .crumb { display: none !important; }
                              .topbar-left { flex: 0 1 auto !important; gap: 6px !important; }
                              .topbar-left .mobile-menu-btn {
                                background: #fff !important;
                                color: #08469f !important;
                                border: 0 !important;
                                min-width: 42px !important;
                                width: 42px !important;
                                max-width: 42px !important;
                                height: 42px !important;
                                padding: 0 !important;
                                font-size: 0 !important;
                                border-radius: 11px !important;
                              }
                              .topbar-left .mobile-menu-btn::after {
                                content: "☰" !important;
                                font-size: 23px !important;
                                line-height: 1 !important;
                              }
                              .topbar .user { gap: 6px !important; }
                              .topbar .user #seamartRefreshBtn,
                              .topbar .user .sm-order-notify-btn {
                                background: #fff !important;
                                color: #0752b5 !important;
                                border: 0 !important;
                                box-shadow: none !important;
                              }
                              .topbar .user #shiftAction {
                                background: #073f99 !important;
                                color: #fff !important;
                                border: 1px solid #ffffff45 !important;
                              }
                              #view .pagehead h1 { color: #073f91 !important; }
                              #view .btn-primary,
                              #view button.btn-primary,
                              #view .pagehead .toolbar .btn-primary {
                                background: #0758c7 !important;
                                color: #fff !important;
                                border-color: #0758c7 !important;
                                box-shadow: 0 4px 12px #0758c72b !important;
                              }
                              #view .stat {
                                background: #fff !important;
                                border: 1px solid #dce8f8 !important;
                                box-shadow: 0 4px 14px #0b3d7712 !important;
                                border-radius: 17px !important;
                              }
                              #view .stat strong { color: #073f91 !important; }
                              #view .stat small { color: #28649f !important; }
                              #view .pill {
                                background: #e8f2ff !important;
                                color: #084da8 !important;
                              }
                              #view .panel {
                                border-color: #dce8f8 !important;
                                box-shadow: 0 4px 14px #0b3d7712 !important;
                              }
                              #view .field:focus {
                                border-color: #397ed5 !important;
                                box-shadow: 0 0 0 3px #0758c71c !important;
                              }
                              #view .odoo-cat.active {
                                background: #e8f2ff !important;
                                color: #0758c7 !important;
                              }
                              #view .odoo-product-price,
                              #view .product-price { color: #0758c7 !important; }
                              #view .pos-category-toggle {
                                color: #0758c7 !important;
                                border-color: #d5e4f8 !important;
                              }
                              #view .nav.active {
                                background: #e8f2ff !important;
                                color: #0758c7 !important;
                              }
                            }
                            /* Android status-bar safe header: keep app controls below system icons. */
                            @media screen and (max-width: 600px) {
                              header.topbar {
                                box-sizing:border-box!important;
                                height:86px!important;
                                min-height:86px!important;
                                padding:26px 8px 6px!important;
                                overflow:visible!important;
                              }
                              header.topbar > .topbar-left { flex:0 0 74px!important; width:74px!important; max-width:74px!important; min-width:0!important; }
                              header.topbar > .topbar-left > .mobile-menu-btn { width:74px!important; min-width:74px!important; max-width:74px!important; height:38px!important; min-height:38px!important; padding:0 4px!important; font-size:11px!important; }
                              header.topbar > .user { flex:1 1 0!important; width:0!important; max-width:none!important; min-width:0!important; gap:4px!important; overflow:visible!important; }
                              header.topbar .user #seamartRefreshBtn, header.topbar .user #smOrderNotifyBtn, header.topbar .user #mobileCartTrigger { flex:0 0 30px!important; width:30px!important; min-width:30px!important; max-width:30px!important; height:38px!important; min-height:38px!important; padding:0!important; }
                              header.topbar .user .sm-order-notify-wrap { flex:0 0 30px!important; width:30px!important; min-width:30px!important; }
                              header.topbar .user #shiftAction { flex:0 0 58px!important; width:58px!important; min-width:58px!important; max-width:58px!important; height:38px!important; min-height:38px!important; padding:0 2px!important; font-size:9px!important; }
                            }
                            /* Final Android-only header fit using actual page selectors. */
                            @media screen and (max-width: 600px) {
                              header.topbar { display:flex!important; flex-flow:row nowrap!important; align-items:center!important; justify-content:space-between!important; gap:5px!important; width:100%!important; min-width:0!important; height:62px!important; min-height:62px!important; padding:6px 8px!important; overflow:hidden!important; }
                              header.topbar > .topbar-left { flex:0 0 82px!important; width:82px!important; min-width:0!important; max-width:82px!important; }
                              header.topbar .mobile-menu-btn { width:100%!important; min-width:0!important; max-width:none!important; height:40px!important; min-height:40px!important; padding:0 5px!important; font-size:11px!important; white-space:nowrap!important; }
                              header.topbar > .user { display:flex!important; flex:1 1 auto!important; width:auto!important; min-width:0!important; max-width:calc(100% - 87px)!important; justify-content:flex-end!important; align-items:center!important; flex-wrap:nowrap!important; gap:4px!important; overflow:hidden!important; }
                              header.topbar .user #seamartRefreshStatus, header.topbar .user #sessionUser, header.topbar .user #sessionAvatar, header.topbar .user button[onclick='accountSettings()'], header.topbar .user button[onclick='logout()'] { display:none!important; }
                              header.topbar .user #seamartRefreshBtn, header.topbar .user #smOrderNotifyBtn, header.topbar .user #mobileCartTrigger { display:inline-flex!important; position:relative!important; flex:0 0 34px!important; width:34px!important; min-width:34px!important; max-width:34px!important; height:40px!important; min-height:40px!important; padding:0!important; margin:0!important; align-items:center!important; justify-content:center!important; border-radius:9px!important; font-size:19px!important; line-height:1!important; white-space:nowrap!important; }
                              header.topbar .user #seamartRefreshBtn { font-size:0!important; }
                              header.topbar .user #seamartRefreshBtn:after { content:'↻'; font-size:23px!important; }
                              header.topbar .user .sm-order-notify-wrap { display:block!important; position:static!important; flex:0 0 34px!important; width:34px!important; min-width:34px!important; }
                              header.topbar .user #shiftAction { display:inline-flex!important; flex:0 1 66px!important; width:66px!important; min-width:58px!important; max-width:66px!important; height:40px!important; min-height:40px!important; padding:0 3px!important; justify-content:center!important; align-items:center!important; font-size:9px!important; line-height:1.1!important; white-space:normal!important; text-align:center!important; }
                              header.topbar .user #mobileCartTrigger b { position:absolute!important; top:-3px!important; right:-3px!important; min-width:15px!important; height:15px!important; margin:0!important; padding:0 3px!important; font-size:9px!important; line-height:15px!important; }
                              #view { padding-bottom:calc(150px + env(safe-area-inset-bottom, 0px))!important; }
                            }
                            @media screen and (max-width: 360px) { header.topbar > .topbar-left { flex-basis:68px!important; width:68px!important; max-width:68px!important; } header.topbar > .user { max-width:calc(100% - 73px)!important; } header.topbar .user #shiftAction { flex-basis:56px!important; width:56px!important; min-width:54px!important; max-width:56px!important; font-size:8px!important; } }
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