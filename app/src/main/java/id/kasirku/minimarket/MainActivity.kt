// Android WebView compatibility build trigger
package id.kasirku.minimarket

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import android.widget.FrameLayout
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
        window.statusBarColor = Color.rgb(13, 71, 161) // Lotte Mart blue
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

                // Use the real launcher state (.open) and real DOM classes from index.html.
                // Do not toggle the unrelated .hidden class: that left the overlay permanently visible.
                val launcherDismissFix = """
                    (function() {
                      if (window.__seaMartLauncherFixV3) return;
                      window.__seaMartLauncherFixV3 = true;
                      function bindLauncher() {
                        var button = document.querySelector('.mobile-menu-btn');
                        var backdrop = document.getElementById('appLauncherBackdrop');
                        var panel = backdrop && backdrop.querySelector('.app-launcher');
                        if (!button || !backdrop || !panel) return false;

                        button.onclick = function(e) {
                          e.preventDefault();
                          e.stopPropagation();
                          if (backdrop.classList.contains('open')) {
                            if (typeof window.closeAppLauncher === 'function') window.closeAppLauncher();
                            else {
                              backdrop.classList.remove('open');
                              backdrop.setAttribute('aria-hidden', 'true');
                            }
                          } else {
                            if (typeof window.toggleAppLauncher === 'function') window.toggleAppLauncher();
                            else {
                              backdrop.classList.add('open');
                              backdrop.setAttribute('aria-hidden', 'false');
                            }
                          }
                          return false;
                        };

                        backdrop.addEventListener('click', function(e) {
                          if (e.target === backdrop) {
                            if (typeof window.closeAppLauncher === 'function') window.closeAppLauncher(e);
                            else {
                              backdrop.classList.remove('open');
                              backdrop.setAttribute('aria-hidden', 'true');
                            }
                          }
                        }, true);

                        // Real menu items are .launcher-row. Their normal openAppPage()
                        // action runs first; this is a safety close for WebView touch events.
                        panel.querySelectorAll('.launcher-row').forEach(function(tile) {
                          tile.addEventListener('click', function() {
                            setTimeout(function() {
                              if (typeof window.closeAppLauncher === 'function') window.closeAppLauncher();
                              else {
                                backdrop.classList.remove('open');
                                backdrop.setAttribute('aria-hidden', 'true');
                              }
                            }, 80);
                          });
                        });
                        return true;
                      }
                      if (!bindLauncher()) {
                        document.addEventListener('DOMContentLoaded', bindLauncher, { once: true });
                        setTimeout(bindLauncher, 300);
                        setTimeout(bindLauncher, 1000);
                      }
                      document.addEventListener('keydown', function(e) {
                        if (e.key === 'Escape') {
                          var backdrop = document.getElementById('appLauncherBackdrop');
                          if (backdrop) {
                            backdrop.classList.remove('open');
                            backdrop.setAttribute('aria-hidden', 'true');
                          }
                        }
                      }, true);
                    })();
                """.trimIndent()
                view.evaluateJavascript(launcherDismissFix, null)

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
                            /* Final Android-only polish: compact Lotte Mart blue header and edge-to-edge catalog. */
                            @media screen and (max-width: 600px) {
                              .topbar { height:64px!important; min-height:64px!important; padding:7px 10px!important; gap:8px!important; background:linear-gradient(105deg,#073b8f 0%,#0756b8 55%,#0877d9 100%)!important; border:0!important; box-shadow:0 3px 12px #063b9125!important; overflow:visible!important; }
                              .topbar-left { flex:0 0 auto!important; width:auto!important; max-width:none!important; }
                              .topbar-left .mobile-menu-btn { width:82px!important; min-width:82px!important; max-width:82px!important; height:42px!important; min-height:42px!important; border-radius:11px!important; background:#fff!important; color:#06448f!important; border:0!important; box-shadow:none!important; font-size:14px!important; font-weight:750!important; padding:0 9px!important; gap:6px!important; }
                              .topbar-left .mobile-menu-btn:after { content:none!important; display:none!important; }
                              .topbar .user { flex:1 1 auto!important; width:auto!important; min-width:0!important; max-width:none!important; display:flex!important; justify-content:flex-end!important; gap:7px!important; overflow:visible!important; }
                              .topbar .user #seamartRefreshStatus,.topbar .user #sessionUser,.topbar .user #sessionAvatar,.topbar .user button[onclick='accountSettings()'],.topbar .user button[onclick='logout()'] { display:none!important; }
                              .topbar .user #seamartRefreshBtn,.topbar .user #smOrderNotifyBtn,.topbar .user .sm-order-notify-wrap { flex:0 0 42px!important; width:42px!important; min-width:42px!important; max-width:42px!important; height:42px!important; min-height:42px!important; padding:0!important; margin:0!important; border:0!important; border-radius:11px!important; background:#fff!important; color:#064b9d!important; box-shadow:none!important; display:inline-flex!important; align-items:center!important; justify-content:center!important; }
                              .topbar .user #seamartRefreshBtn { font-size:0!important; opacity:1!important; }
                              .topbar .user #seamartRefreshBtn:after { content:'↻'; font-size:24px!important; color:#064b9d!important; }
                              .topbar .user #shiftAction { flex:0 0 94px!important; width:94px!important; min-width:94px!important; max-width:94px!important; height:42px!important; min-height:42px!important; padding:0 6px!important; border:1px solid #ffffff55!important; border-radius:11px!important; background:#073f91!important; color:#fff!important; font-size:11px!important; font-weight:700!important; white-space:nowrap!important; }
                              .topbar .user #mobileCartTrigger { flex:0 0 38px!important; width:38px!important; min-width:38px!important; max-width:38px!important; height:42px!important; min-height:42px!important; border-radius:11px!important; }
                              #view, #view * { box-sizing:border-box; }
                              #view .odoo-pos-layout { display:flex!important; flex-direction:column!important; align-items:stretch!important; gap:10px!important; width:100%!important; max-width:100%!important; min-width:0!important; margin:0!important; }
                              #view .odoo-category-panel,#view .odoo-catalog-panel,#view .odoo-order-panel { width:100%!important; min-width:0!important; max-width:100%!important; margin-left:0!important; margin-right:0!important; }
                              #view .odoo-catalog-panel { padding:10px!important; overflow:hidden!important; }
                              #view #posproducts,#view .odoo-products,#view .pos-featured,#view .pos-all-products { width:100%!important; min-width:0!important; max-width:100%!important; }
                              #view #posproducts .pos-featured-grid,#view #posproducts .pos-products-grid,#view #posproducts .odoo-products { display:grid!important; grid-template-columns:repeat(2,minmax(0,1fr))!important; gap:9px!important; width:100%!important; min-width:0!important; }
                              #view #posproducts .odoo-product { width:100%!important; min-width:0!important; max-width:100%!important; padding:8px!important; overflow:hidden!important; border-radius:10px!important; }
                              #view #posproducts .odoo-product-image { width:100%!important; height:clamp(76px,25vw,112px)!important; min-height:0!important; margin-bottom:7px!important; }
                              #view #posproducts .odoo-product-name,#view #posproducts .odoo-product b { display:-webkit-box!important; -webkit-line-clamp:2!important; -webkit-box-orient:vertical!important; white-space:normal!important; overflow:hidden!important; overflow-wrap:anywhere!important; font-size:12px!important; line-height:1.3!important; }
                              #view .content,#view .odoo-pos-layout,#view .odoo-catalog-panel { overflow-x:hidden!important; }
                            }
                            @media screen and (max-width: 380px) {
                              .topbar { padding-left:7px!important; padding-right:7px!important; gap:5px!important; }
                              .topbar-left .mobile-menu-btn { width:74px!important; min-width:74px!important; max-width:74px!important; }
                              .topbar .user { gap:5px!important; }
                              .topbar .user #seamartRefreshBtn,.topbar .user #smOrderNotifyBtn,.topbar .user .sm-order-notify-wrap { flex-basis:38px!important; width:38px!important; min-width:38px!important; max-width:38px!important; }
                              .topbar .user #shiftAction { flex-basis:84px!important; width:84px!important; min-width:84px!important; max-width:84px!important; font-size:10px!important; }
                              #view .odoo-catalog-panel { padding:8px!important; }
                              #view #posproducts .pos-featured-grid,#view #posproducts .pos-products-grid,#view #posproducts .odoo-products { gap:7px!important; }
                            }
                            /* Android WebView header layout; native window insets reserve status/navigation bars. */
                            @media screen and (max-width: 600px) {
                              .topbar { box-sizing:border-box!important; display:flex!important; flex-flow:row nowrap!important; align-items:center!important; justify-content:space-between!important; gap:5px!important; width:100%!important; min-width:0!important; height:62px!important; min-height:62px!important; padding:6px 8px!important; overflow:hidden!important; }
                              .topbar-left { flex:0 0 82px!important; width:82px!important; min-width:0!important; max-width:82px!important; }
                              .topbar-left .mobile-menu-btn { display:inline-flex!important; align-items:center!important; justify-content:center!important; width:82px!important; min-width:82px!important; max-width:82px!important; height:40px!important; min-height:40px!important; padding:0 5px!important; font-size:12px!important; white-space:nowrap!important; }
                              .topbar-left .mobile-menu-btn:after { content:none!important; display:none!important; }
                              .topbar .user { display:flex!important; flex:1 1 0!important; width:0!important; min-width:0!important; max-width:none!important; justify-content:flex-end!important; align-items:center!important; flex-wrap:nowrap!important; gap:4px!important; overflow:hidden!important; }
                              .topbar .user #seamartRefreshStatus, .topbar .user #sessionUser, .topbar .user #sessionAvatar, .topbar .user button[onclick='accountSettings()'], .topbar .user button[onclick='logout()'] { display:none!important; }
                              .topbar .user #seamartRefreshBtn, .topbar .user #smOrderNotifyBtn, .topbar .user #mobileCartTrigger { display:inline-flex!important; position:relative!important; flex:0 0 34px!important; width:34px!important; min-width:34px!important; max-width:34px!important; height:40px!important; min-height:40px!important; padding:0!important; margin:0!important; align-items:center!important; justify-content:center!important; border-radius:9px!important; font-size:19px!important; line-height:1!important; white-space:nowrap!important; }
                              .topbar .user #seamartRefreshBtn { font-size:0!important; }
                              .topbar .user #seamartRefreshBtn:after { content:'↻'; font-size:23px!important; }
                              .topbar .user .sm-order-notify-wrap { display:block!important; position:static!important; flex:0 0 34px!important; width:34px!important; min-width:34px!important; }
                              .topbar .user #shiftAction { display:inline-flex!important; flex:0 1 66px!important; width:66px!important; min-width:58px!important; max-width:66px!important; height:40px!important; min-height:40px!important; padding:0 3px!important; justify-content:center!important; align-items:center!important; font-size:9px!important; line-height:1.1!important; white-space:normal!important; text-align:center!important; }
                              .topbar .user #mobileCartTrigger b { position:absolute!important; top:-3px!important; right:-3px!important; min-width:15px!important; height:15px!important; margin:0!important; padding:0 3px!important; font-size:9px!important; line-height:15px!important; }
                            }
                            @media screen and (max-width: 360px) { .topbar-left { flex-basis:70px!important; width:70px!important; max-width:70px!important; } .topbar-left .mobile-menu-btn { width:70px!important; min-width:70px!important; max-width:70px!important; } .topbar .user #shiftAction { flex-basis:54px!important; width:54px!important; min-width:54px!important; max-width:54px!important; font-size:8px!important; } }
                            /* Odoo-inspired Android header: separate from status bar, white toolbar, compact controls. */
                            @media screen and (max-width: 600px) {
                              .topbar {
                                position:relative!important;
                                margin:9px 10px 8px!important;
                                width:calc(100% - 20px)!important;
                                height:54px!important; min-height:54px!important;
                                padding:6px 9px!important;
                                border:1px solid #e5e7eb!important;
                                border-radius:10px!important;
                                background:#ffffff!important;
                                color:#374151!important;
                                box-shadow:0 1px 4px rgba(15,23,42,.08)!important;
                                overflow:hidden!important;
                              }
                              .topbar-left { flex:1 1 auto!important; width:auto!important; min-width:0!important; max-width:none!important; display:flex!important; align-items:center!important; gap:9px!important; }
                              .topbar-left .mobile-menu-btn {
                                width:38px!important; min-width:38px!important; max-width:38px!important;
                                height:38px!important; min-height:38px!important;
                                padding:0!important; border:1px solid #e5e7eb!important;
                                border-radius:8px!important; background:#f8fafc!important;
                                color:#334155!important; font-size:0!important;
                              }
                              .topbar-left .mobile-menu-btn:before { content:'☰'; font-size:19px!important; }
                              .topbar-left .crumb { display:block!important; min-width:0!important; overflow:hidden!important; text-overflow:ellipsis!important; white-space:nowrap!important; color:#334155!important; font-size:14px!important; font-weight:650!important; }
                              .topbar .user { flex:0 0 auto!important; width:auto!important; min-width:0!important; gap:6px!important; overflow:visible!important; }
                              .topbar .user #seamartRefreshBtn,.topbar .user #smOrderNotifyBtn,.topbar .user #mobileCartTrigger {
                                background:#f8fafc!important; color:#334155!important;
                                border:1px solid #e5e7eb!important; border-radius:8px!important;
                                height:38px!important; min-height:38px!important;
                              }
                              .topbar .user #shiftAction {
                                background:#714b67!important; color:#fff!important;
                                border:1px solid #714b67!important; border-radius:8px!important;
                                height:38px!important; min-height:38px!important;
                              }
                            }
                            @media screen and (max-width: 380px) {
                              .topbar { margin:8px 7px 7px!important; width:calc(100% - 14px)!important; padding:5px 6px!important; }
                              .topbar-left { gap:6px!important; }
                              .topbar-left .crumb { font-size:12px!important; }
                              .topbar .user { gap:4px!important; }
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
                            /* Keep Android launcher button above page layers and prevent hidden overlay from intercepting taps. */
                            @media screen and (max-width: 850px) {
                              header.topbar { position:relative!important; z-index:10001!important; }
                              .app-launcher-trigger { position:relative!important; z-index:10002!important; pointer-events:auto!important; touch-action:manipulation!important; }
                              #appLauncherBackdrop:not(.open) { display:none!important; visibility:hidden!important; pointer-events:none!important; }
                              #appLauncherBackdrop.open { display:block!important; visibility:visible!important; pointer-events:auto!important; }
                            }
/* Android launcher: compact floating Odoo-style menu. */
                            @media screen and (max-width: 850px) {
                              #appLauncherBackdrop {
                                position:fixed!important;
                                inset:0!important;
                                z-index:9999!important;
                                display:flex!important;
                                align-items:flex-start!important;
                                justify-content:center!important;
                                padding:calc(env(safe-area-inset-top, 0px) + 72px) 12px 12px!important;
                                overflow:auto!important;
                                pointer-events:auto!important;
                                background:rgba(15,23,42,.20)!important;
                              }
                              #appLauncherBackdrop:not(.open) { display:none!important; }
                              #appLauncherBackdrop .app-launcher {
                                box-sizing:border-box!important;
                                width:100%!important;
                                max-width:420px!important;
                                height:auto!important;
                                max-height:42vh!important;
                                min-height:0!important;
                                margin:0 auto!important;
                                padding:9px 9px 7px!important;
                                border:1px solid #e1e5e9!important;
                                border-radius:10px!important;
                                box-shadow:0 5px 16px rgba(15,23,42,.14)!important;
                                overflow-y:auto!important;
                                pointer-events:auto!important;
                              }
                              #appLauncherBackdrop .launcher-section-title {
                                font-size:9px!important;
                                margin:0 4px 4px!important;
                                letter-spacing:.6px!important;
                              }
                              #appLauncherBackdrop .launcher-grid {
                                display:grid!important;
                                grid-template-columns:repeat(4,minmax(0,1fr))!important;
                                gap:3px!important;
                              }
                              #appLauncherBackdrop .launcher-row {
                                box-sizing:border-box!important;
                                min-width:0!important;
                                min-height:55px!important;
                                gap:3px!important;
                                padding:3px 1px!important;
                                border-radius:6px!important;
                                font-size:9px!important;
                                line-height:1.1!important;
                              }
                              #appLauncherBackdrop .launcher-icon {
                                width:27px!important;
                                height:27px!important;
                                border-radius:7px!important;
                              }
                              #appLauncherBackdrop .launcher-icon svg {
                                width:18px!important;
                                height:18px!important;
                              }
                              #appLauncherBackdrop .launcher-divider {
                                margin:5px 0!important;
                              }
                              #appLauncherBackdrop .app-launcher > :last-child {
                                margin-top:4px!important;
                                padding-top:4px!important;
                                font-size:9px!important;
                              }
                            }
/* Final Odoo toolbar correction: single menu icon, neutral white launcher button, Odoo purple actions. */
                            @media screen and (max-width: 600px) {
                              .topbar-left .mobile-menu-btn {
                                flex:0 0 auto!important;
                                width:auto!important; min-width:82px!important; max-width:92px!important;
                                padding:0 10px!important;
                                gap:7px!important;
                                background:#fff!important;
                                color:#374151!important;
                                font-size:13px!important;
                                font-weight:600!important;
                                white-space:nowrap!important;
                                border:1px solid #e5e7eb!important;
                              }
                              .topbar-left .mobile-menu-btn:before { content:none!important; display:none!important; }
                              .topbar-left .mobile-menu-btn:after { content:none!important; display:none!important; }
                              .topbar .user #seamartRefreshBtn:after { color:#714b67!important; }
                            }
/* Odoo-inspired Android app bar: clean white navbar, compact controls, subtle divider. */
                            @media screen and (max-width: 600px) {
                              .topbar { display:flex!important; align-items:center!important; justify-content:space-between!important; gap:8px!important; width:100%!important; height:58px!important; min-height:58px!important; padding:6px 10px!important; background:#fff!important; color:#374151!important; border:0!important; border-bottom:1px solid #e5e7eb!important; border-radius:0!important; box-shadow:0 1px 3px rgba(0,0,0,.06)!important; overflow:visible!important; }
                              .topbar-left { display:flex!important; align-items:center!important; flex:1 1 auto!important; min-width:0!important; width:auto!important; max-width:none!important; gap:10px!important; }
                              .topbar-left .mobile-menu-btn { display:inline-flex!important; align-items:center!important; justify-content:center!important; flex:0 0 38px!important; width:38px!important; min-width:38px!important; max-width:38px!important; height:38px!important; min-height:38px!important; padding:0!important; border:1px solid #e5e7eb!important; border-radius:6px!important; background:#fff!important; color:#714b67!important; box-shadow:none!important; font-size:0!important; }
                              .topbar-left .mobile-menu-btn:before { content:'☰'; font-size:19px!important; line-height:1!important; }
                              .topbar-left .mobile-menu-btn:after { content:none!important; display:none!important; }
                              .topbar-left .crumb { display:block!important; flex:1 1 auto!important; min-width:0!important; overflow:hidden!important; text-overflow:ellipsis!important; white-space:nowrap!important; color:#374151!important; font-size:14px!important; font-weight:600!important; }
                              .topbar .user { display:flex!important; align-items:center!important; justify-content:flex-end!important; flex:0 0 auto!important; width:auto!important; min-width:0!important; max-width:none!important; gap:6px!important; overflow:visible!important; }
                              .topbar .user #seamartRefreshStatus,.topbar .user #sessionUser,.topbar .user #sessionAvatar,.topbar .user button[onclick='accountSettings()'],.topbar .user button[onclick='logout()'] { display:none!important; }
                              .topbar .user #seamartRefreshBtn,.topbar .user #smOrderNotifyBtn,.topbar .user .sm-order-notify-wrap,.topbar .user #mobileCartTrigger { display:inline-flex!important; position:relative!important; align-items:center!important; justify-content:center!important; flex:0 0 36px!important; width:36px!important; min-width:36px!important; max-width:36px!important; height:36px!important; min-height:36px!important; padding:0!important; margin:0!important; border:1px solid #e5e7eb!important; border-radius:6px!important; background:#fff!important; color:#714b67!important; box-shadow:none!important; }
                              .topbar .user #seamartRefreshBtn { font-size:0!important; }
                              .topbar .user #seamartRefreshBtn:after { content:'↻'; font-size:21px!important; color:#714b67!important; }
                              .topbar .user .sm-order-notify-wrap { border:0!important; }
                              .topbar .user #shiftAction { display:inline-flex!important; align-items:center!important; justify-content:center!important; flex:0 1 76px!important; width:76px!important; min-width:68px!important; max-width:76px!important; height:36px!important; min-height:36px!important; padding:0 5px!important; border:1px solid #714b67!important; border-radius:6px!important; background:#714b67!important; color:#fff!important; font-size:10px!important; font-weight:600!important; white-space:nowrap!important; }
                              .topbar .user #mobileCartTrigger b { position:absolute!important; top:-5px!important; right:-5px!important; min-width:15px!important; height:15px!important; margin:0!important; padding:0 3px!important; border-radius:9px!important; background:#dc3545!important; color:#fff!important; font-size:9px!important; line-height:15px!important; }
                            }

                            /* Android-only compact Odoo-style app launcher */
                            #appLauncherBackdrop {
                              inset: 124px 0 0 !important;
                              padding: 0 8px 12px !important;
                              box-sizing: border-box !important;
                            }
                            #appLauncherBackdrop .app-launcher {
                              width: 100% !important;
                              max-width: 100% !important;
                              max-height: 64dvh !important;
                              margin: 0 auto !important;
                              padding: 12px 10px 12px !important;
                              border-radius: 0 0 14px 14px !important;
                              overflow-x: hidden !important;
                              overflow-y: auto !important;
                              box-sizing: border-box !important;
                            }
                            #appLauncherBackdrop .launcher-section-title {
                              margin: 2px 4px 7px !important;
                              font-size: 10px !important;
                              line-height: 1.2 !important;
                              letter-spacing: 1px !important;
                            }
                            #appLauncherBackdrop .launcher-grid,
                            #appLauncherBackdrop .admin-grid {
                              grid-template-columns: repeat(3, minmax(0, 1fr)) !important;
                              gap: 5px 4px !important;
                            }
                            #appLauncherBackdrop .launcher-row {
                              min-width: 0 !important;
                              min-height: 66px !important;
                              height: auto !important;
                              padding: 5px 2px !important;
                              gap: 4px !important;
                              font-size: 10px !important;
                              line-height: 1.15 !important;
                              font-weight: 650 !important;
                              overflow-wrap: anywhere !important;
                            }
                            #appLauncherBackdrop .launcher-icon {
                              width: 36px !important;
                              height: 36px !important;
                              min-width: 36px !important;
                              min-height: 36px !important;
                              border-radius: 10px !important;
                            }
                            #appLauncherBackdrop .launcher-icon svg {
                              width: 23px !important;
                              height: 23px !important;
                              stroke-width: 2.2 !important;
                            }
                            #appLauncherBackdrop .launcher-divider {
                              margin: 7px 0 8px !important;
                            }
                            #appLauncherBackdrop .launcher-footer {
                              margin-top: 7px !important;
                              padding-top: 7px !important;
                              font-size: 10px !important;
                            }
                            @media screen and (max-width: 380px) { .topbar { padding-left:7px!important; padding-right:7px!important; gap:5px!important; } .topbar-left { gap:7px!important; } .topbar-left .mobile-menu-btn { flex-basis:34px!important; width:34px!important; min-width:34px!important; max-width:34px!important; } .topbar .user { gap:4px!important; } .topbar .user #seamartRefreshBtn,.topbar .user #smOrderNotifyBtn,.topbar .user .sm-order-notify-wrap,.topbar .user #mobileCartTrigger { flex-basis:32px!important; width:32px!important; min-width:32px!important; max-width:32px!important; } .topbar .user #shiftAction { flex-basis:66px!important; width:66px!important; min-width:62px!important; max-width:66px!important; font-size:9px!important; } }
                          `;


                            /* Compact Odoo-style menu shared with web; keep it below status bar. */
                            #appLauncherBackdrop { position:fixed!important; inset:0!important; z-index:2147482000!important; display:none; align-items:flex-start!important; justify-content:flex-start!important; padding:calc(env(safe-area-inset-top,0px) + 9px) 10px 12px!important; background:rgba(15,23,42,.22)!important; overflow:auto!important; box-sizing:border-box!important; }
                            #appLauncherBackdrop.open { display:flex!important; }
                            #appLauncherBackdrop .app-launcher { position:relative!important; top:auto!important; left:auto!important; width:min(370px,calc(100vw - 20px))!important; max-width:370px!important; max-height:min(68vh,540px)!important; min-height:0!important; margin:0!important; padding:8px 10px!important; border:1px solid #e3eaf2!important; border-radius:14px!important; background:#fff!important; box-shadow:0 14px 38px rgba(15,35,65,.22)!important; overflow-x:hidden!important; overflow-y:auto!important; box-sizing:border-box!important; }
                            #appLauncherBackdrop .launcher-brand { height:39px!important; min-height:39px!important; display:flex!important; align-items:center!important; gap:9px!important; padding:0 2px 7px!important; border-bottom:1px solid #e8edf3!important; margin:0 0 5px!important; }
                            #appLauncherBackdrop .launcher-brandmark { width:28px!important; height:28px!important; flex:0 0 28px!important; border-radius:8px!important; font-size:17px!important; }
                            #appLauncherBackdrop .launcher-brand strong { font-size:15px!important; line-height:1.1!important; }
                            #appLauncherBackdrop .launcher-close { margin-left:auto!important; width:29px!important; height:29px!important; min-width:29px!important; min-height:29px!important; padding:0!important; border:0!important; border-radius:7px!important; background:#f1f5f9!important; color:#334155!important; font-size:21px!important; }
                            #appLauncherBackdrop .launcher-list { display:flex!important; flex-direction:column!important; gap:0!important; }
                            #appLauncherBackdrop .launcher-row { width:100%!important; min-height:39px!important; height:39px!important; display:flex!important; align-items:center!important; gap:9px!important; padding:4px 7px!important; margin:0!important; border:0!important; border-bottom:1px solid #edf1f5!important; border-radius:0!important; background:#fff!important; color:#142b4d!important; text-align:left!important; box-shadow:none!important; touch-action:manipulation!important; }
                            #appLauncherBackdrop .launcher-row:last-child { border-bottom:0!important; }
                            #appLauncherBackdrop .launcher-row>span { width:25px!important; flex:0 0 25px!important; text-align:center!important; color:#0870c9!important; font-size:17px!important; line-height:1!important; }
                            #appLauncherBackdrop .launcher-row b { flex:1!important; font-size:12px!important; font-weight:650!important; }
                            #appLauncherBackdrop .launcher-row i { color:#718096!important; font-size:20px!important; }
                            #appLauncherBackdrop .launcher-row:hover,#appLauncherBackdrop .launcher-row.active { background:#eaf3ff!important; color:#064f9d!important; }
                            /* Compact Odoo-style launcher for Android APK */
                            #appLauncherBackdrop { background:rgba(15,35,65,.22)!important; }
                            #appLauncherBackdrop .app-launcher { left:10px!important; top:8px!important; width:min(320px,calc(100vw - 20px))!important; max-width:320px!important; max-height:calc(100dvh - 78px)!important; min-height:0!important; padding:8px 10px 7px!important; border-radius:15px!important; }
                            #appLauncherBackdrop .launcher-brand { height:37px!important; min-height:37px!important; padding:0 2px 6px!important; margin:0 0 4px!important; }
                            #appLauncherBackdrop .launcher-brandmark { width:27px!important; height:27px!important; flex:0 0 27px!important; font-size:16px!important; }
                            #appLauncherBackdrop .launcher-brand strong { font-size:14px!important; }
                            #appLauncherBackdrop .launcher-close { width:28px!important; height:28px!important; min-width:28px!important; min-height:28px!important; font-size:20px!important; }
                            #appLauncherBackdrop .launcher-row { min-height:37px!important; height:37px!important; gap:8px!important; padding:3px 6px!important; }
                            #appLauncherBackdrop .launcher-row>span { width:23px!important; flex:0 0 23px!important; font-size:16px!important; }
                            #appLauncherBackdrop .launcher-row b { font-size:11.5px!important; }
                            #appLauncherBackdrop .launcher-row i { font-size:18px!important; }
                            /* Final compact Odoo-style launcher sizing for APK */
                            #appLauncherBackdrop { inset:56px 0 0!important; padding:7px 10px 10px!important; align-items:flex-start!important; justify-content:flex-start!important; }
                            #appLauncherBackdrop .app-launcher { position:relative!important; top:8px!important; left:10px!important; width:min(320px,calc(100vw - 20px))!important; max-width:320px!important; max-height:min(66dvh,470px)!important; min-height:0!important; padding:8px 10px 7px!important; border-radius:13px!important; overflow-y:auto!important; }
                            #appLauncherBackdrop .launcher-brand { height:36px!important; min-height:36px!important; padding:0 2px 5px!important; margin:0 0 3px!important; }
                            #appLauncherBackdrop .launcher-brandmark { width:26px!important; height:26px!important; flex:0 0 26px!important; font-size:15px!important; }
                            #appLauncherBackdrop .launcher-brand strong { font-size:14px!important; }
                            #appLauncherBackdrop .launcher-close { width:27px!important; height:27px!important; min-width:27px!important; min-height:27px!important; font-size:19px!important; }
                            #appLauncherBackdrop .launcher-row { height:35px!important; min-height:35px!important; padding:3px 6px!important; gap:8px!important; border-radius:0!important; touch-action:manipulation!important; }
                            #appLauncherBackdrop .launcher-row>span { width:23px!important; flex:0 0 23px!important; font-size:16px!important; }
                            #appLauncherBackdrop .launcher-row b { font-size:12px!important; font-weight:650!important; }
                            #appLauncherBackdrop .launcher-row i { font-size:17px!important; }
                            #appLauncherBackdrop .launcher-list { display:flex!important; flex-direction:column!important; gap:0!important; }
                            body.launcher-open { overflow:hidden!important; }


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

        // Draw edge-to-edge, but inset the WebView container itself so HTML never
        // renders beneath Android's status bar, cutout, or navigation bar.
        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.rgb(13, 71, 161)) // Lotte Mart blue status bar backdrop
            clipToPadding = true
            addView(
                webView,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
        }
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            view.setPadding(
                bars.left,
                bars.top,
                bars.right,
                maxOf(bars.bottom, ime.bottom)
            )
            insets
        }
        setContentView(root)
        ViewCompat.requestApplyInsets(root)

        // Buka halaman kasir SeaMart POS, bukan halaman toko online.
        webView.loadUrl("https://seamartstore.id/kasir?seamartPlatform=android&seamartAppVersion=1.0")

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                // Close the app launcher first; only navigate back when no overlay is open.
                webView.evaluateJavascript(
                    "(function(){var b=document.getElementById('appLauncherBackdrop');if(b && b.classList.contains('open')){b.classList.remove('open');b.setAttribute('aria-hidden','true');return 'closed';}return 'none';})()"
                ) { result ->
                    if (result == "\"closed\"") return@evaluateJavascript
                    if (webView.canGoBack()) webView.goBack() else {
                        isEnabled = false
                        onBackPressedDispatcher.onBackPressed()
                    }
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