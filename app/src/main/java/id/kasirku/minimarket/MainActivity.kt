package id.kasirku.minimarket

import android.annotation.SuppressLint
import android.app.Activity
import android.os.Bundle
import android.util.Log
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import android.graphics.Color
import android.view.View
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
    private var mainFrameRetryCount: Int = 0

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
                        setBackgroundColor(Color.rgb(245, 247, 249))
                        setLayerType(View.LAYER_TYPE_HARDWARE, null)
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
                        settings.allowFileAccess = false
                        settings.allowContentAccess = true
                        settings.cacheMode = android.webkit.WebSettings.LOAD_DEFAULT
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) settings.safeBrowsingEnabled = true
                        settings.userAgentString = settings.userAgentString.replace("; wv", "").replace("Version/4.0 ", "")
                        android.webkit.CookieManager.getInstance().setAcceptCookie(true)
                        android.webkit.CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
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
                                Log.e("SeaMartWebView", "Main frame error: ${error.errorCode} ${error.description}")
                                // DNS and temporary network failures can be transient on Android WebView.
                                // Retry the real POS URL before replacing the page with an error screen.
                                if (this@MainActivity.mainFrameRetryCount < 3) {
                                    this@MainActivity.mainFrameRetryCount += 1
                                    val attempt = this@MainActivity.mainFrameRetryCount
                                    val delayMs = 1500L * attempt
                                    Log.w("SeaMartWebView", "Retrying POS URL, attempt $attempt in ${delayMs}ms")
                                    view.postDelayed({
                                        if (!isFinishing && !isDestroyed) view.loadUrl(POS_URL)
                                    }, delayMs)
                                    return
                                }
                                this@MainActivity.mainFrameRetryCount = 0
                                view.loadDataWithBaseURL(
                                    POS_URL,
                                    """<!doctype html><html lang="id"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><body style="margin:0;min-height:100vh;display:grid;place-items:center;background:#f3f7f6;font:16px Arial;color:#183b32"><main style="max-width:360px;margin:24px;padding:28px;background:white;border-radius:18px;text-align:center"><h2>SeaMart POS</h2><p>Halaman gagal dimuat: ${error.description}</p><button onclick="location.href='https://seamartstore.id/'" style="padding:13px 22px;background:#006964;color:white;border:0;border-radius:10px">Coba Lagi</button></main></body></html>""",
                                    "text/html", "UTF-8", null
                                )
                            }

                            override fun onPageStarted(view: WebView, url: String, favicon: android.graphics.Bitmap?) {
                                canGoBack = view.canGoBack()
                                Log.i("SeaMartWebView", "Loading: $url")
                            }

                            override fun onPageFinished(view: WebView, url: String) {
                                canGoBack = view.canGoBack()
                                Log.i("SeaMartWebView", "Page finished: $url")
                                android.webkit.CookieManager.getInstance().flush()
                                view.evaluateJavascript(
                                    """(function(){
                                      if(window.__smAndroidDiagnosticsV3)return;
                                      window.__smAndroidDiagnosticsV3=true;
                                      window.print=function(){if(window.SeaMartAndroid)window.SeaMartAndroid.printPage();};
                                      var lastError='none';
                                      window.addEventListener('error',function(e){lastError=(e.message||'JS error')+' '+(e.filename||'')+':'+(e.lineno||0);});
                                      window.addEventListener('unhandledrejection',function(e){lastError='Promise rejection: '+String(e.reason&&e.reason.message||e.reason||'unknown');});
                                      function snapshot(){
                                        var v=document.getElementById('view'),l=document.getElementById('loginroot'),a=document.querySelector('.app'),b=document.body;
                                        return {url:location.href,ready:document.readyState,ua:navigator.userAgent,bodyText:(b&&b.innerText||'').trim().slice(0,350),viewExists:!!v,viewText:(v&&v.innerText||'').trim().slice(0,350),viewHtmlLength:v?(v.innerHTML||'').length:-1,viewDisplay:v?getComputedStyle(v).display:'missing',viewVisibility:v?getComputedStyle(v).visibility:'missing',loginExists:!!l,loginText:(l&&l.innerText||'').trim().slice(0,200),appDisplay:a?getComputedStyle(a).display:'missing',pageFunction:typeof window.page,loginFunction:typeof window.showLogin,error:lastError};
                                      }
                                      function showReport(s){
                                        var p=document.getElementById('sm-android-diagnostic-panel');
                                        if(!p){p=document.createElement('section');p.id='sm-android-diagnostic-panel';document.body.appendChild(p);}
                                        p.style.cssText='position:fixed!important;z-index:2147483647!important;inset:12px!important;display:block!important;visibility:visible!important;opacity:1!important;overflow:auto!important;background:#fff!important;color:#173b46!important;border:3px solid #0b9b82!important;border-radius:16px!important;padding:16px!important;font:13px/1.5 Arial,sans-serif!important;box-shadow:0 8px 30px #003c3c55!important';
                                        p.innerHTML='<h2>SeaMart POS — Diagnostik Android</h2><p>WebView membuka situs, tetapi konten POS tidak terdeteksi. Kirim screenshot panel ini.</p><pre style="white-space:pre-wrap;overflow-wrap:anywhere;background:#f2f8f6;padding:10px;border-radius:8px"></pre><button id="sm-retry" style="width:100%;padding:13px;background:#087b70;color:white;border:0;border-radius:9px">Muat Ulang</button>';
                                        p.querySelector('pre').textContent=JSON.stringify(s,null,2);
                                        p.querySelector('#sm-retry').onclick=function(){location.reload();};
                                      }
                                      setTimeout(function(){
                                        var s=snapshot(),v=document.getElementById('view'),l=document.getElementById('loginroot');
                                        var viewText=(v&&v.innerText||'').trim(),loginText=(l&&l.innerText||'').trim();
                                        if(viewText.length>0||loginText.length>0)return;
                                        showReport(s);
                                      },6000);
                                    })();""",
                                    null
                                )
                            }
                        }

                        webChromeClient = object : WebChromeClient() {
                            override fun onConsoleMessage(message: android.webkit.ConsoleMessage): Boolean {
                                val line = "${message.message()} -- ${message.sourceId()}:${message.lineNumber()}"
                                if (message.messageLevel() == android.webkit.ConsoleMessage.MessageLevel.ERROR) Log.e("SeaMartWebConsole", line)
                                else if (message.messageLevel() == android.webkit.ConsoleMessage.MessageLevel.WARNING) Log.w("SeaMartWebConsole", line)
                                else Log.d("SeaMartWebConsole", line)
                                return true
                            }
                        }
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

private class WebPrintBridge(private val activity: Activity, private val view: WebView) {
    @JavascriptInterface
    fun printPage() {
        activity.runOnUiThread {
            try {
                val manager = activity.getSystemService(Activity.PRINT_SERVICE) as PrintManager
                manager.print("SeaMart POS", view.createPrintDocumentAdapter("SeaMart-POS-Struk"), PrintAttributes.Builder().build())
            } catch (e: Exception) {
                Toast.makeText(activity, "Cetak gagal: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }
}
