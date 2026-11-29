package id.kasirku.minimarket

import android.annotation.SuppressLint
import android.app.Activity
import android.os.Bundle
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import android.graphics.Color
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView

private const val POS_URL = "https://seamartstore.id/"

class MainActivity : ComponentActivity() {
    private var webView: WebView? = null

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Keep Android status and navigation bars outside the WebView content.
        WindowCompat.setDecorFitsSystemWindows(window, true)
        window.statusBarColor = Color.rgb(0, 105, 100)
        window.navigationBarColor = Color.rgb(205, 242, 242)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = true
        }
        setContent {
            var canGoBack by remember { mutableStateOf(false) }
            BackHandler(enabled = canGoBack) { webView?.goBack() }
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { context ->
                    WebView(context).apply {
                        webView = this
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.databaseEnabled = true
                        settings.loadsImagesAutomatically = true
                        settings.javaScriptCanOpenWindowsAutomatically = true
                        settings.setSupportMultipleWindows(false)
                        settings.useWideViewPort = true
                        settings.loadWithOverviewMode = true
                        settings.builtInZoomControls = false
                        settings.displayZoomControls = false
                        CookieManagerCompat.enable(this)
                        addJavascriptInterface(WebPrintBridge(this@MainActivity, this), "SeaMartAndroid")
                        webViewClient = object : WebViewClient() {
                            override fun onReceivedError(
                                view: WebView,
                                request: android.webkit.WebResourceRequest,
                                error: android.webkit.WebResourceError
                            ) {
                                super.onReceivedError(view, request, error)
                                if (!request.isForMainFrame) return
                                canGoBack = false
                                view.loadDataWithBaseURL(
                                    POS_URL,
                                    """
                                    <!doctype html>
                                    <html lang="id">
                                    <meta name="viewport" content="width=device-width,initial-scale=1">
                                    <meta charset="utf-8">
                                    <body style="margin:0;min-height:100vh;display:grid;place-items:center;background:#f3f7f6;font-family:Arial,sans-serif;color:#183b32">
                                      <main style="max-width:360px;margin:24px;padding:28px;background:white;border-radius:18px;text-align:center;box-shadow:0 8px 30px #1232">
                                        <h2 style="margin:0 0 12px">SeaMart POS</h2>
                                        <p style="line-height:1.5">Halaman belum dapat dimuat. Periksa koneksi internet, lalu coba lagi.</p>
                                        <button onclick="location.href='https://seamartstore.id/'" style="border:0;border-radius:10px;padding:13px 22px;background:#006964;color:white;font-size:16px;font-weight:bold">Coba Lagi</button>
                                      </main>
                                    </body>
                                    </html>
                                    """.trimIndent(),
                                    "text/html",
                                    "UTF-8",
                                    null
                                )
                            }

                            override fun onPageFinished(view: WebView, url: String) {
                                canGoBack = view.canGoBack()
                                view.evaluateJavascript(
                                    "(function(){window.print=function(){if(window.SeaMartAndroid){window.SeaMartAndroid.printPage();}};})();",
                                    null
                                )
                            }
                            override fun onPageStarted(view: WebView, url: String, favicon: android.graphics.Bitmap?) {
                                canGoBack = view.canGoBack()
                            }
                        }
                        webChromeClient = WebChromeClient()
                        loadUrl(POS_URL)
                    }
                },
                update = { view -> webView = view }
            )
        }
    }

    override fun onDestroy() {
        webView?.apply { stopLoading(); destroy() }
        webView = null
        super.onDestroy()
    }
}

private object CookieManagerCompat {
    fun enable(view: WebView) {
        android.webkit.CookieManager.getInstance().setAcceptCookie(true)
        android.webkit.CookieManager.getInstance().setAcceptThirdPartyCookies(view, true)
    }
}

private class WebPrintBridge(private val activity: Activity, private val view: WebView) {
    @JavascriptInterface
    fun printPage() {
        activity.runOnUiThread {
            try {
                val manager = activity.getSystemService(Activity.PRINT_SERVICE) as PrintManager
                val adapter = view.createPrintDocumentAdapter("SeaMart-POS-Struk")
                manager.print("SeaMart POS", adapter, PrintAttributes.Builder().build())
            } catch (e: Exception) {
                Toast.makeText(activity, "Cetak gagal: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }
}
