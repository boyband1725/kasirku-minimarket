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
                                Log.e("SeaMartWebView", "Main frame error: ${error.errorCode} ${error.description}")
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

                            override fun onPageStarted(view: WebView, url: String, favicon: android.graphics.Bitmap?) {
                                canGoBack = view.canGoBack()
                                Log.i("SeaMartWebView", "Loading: $url")
                            }

                            override fun onPageFinished(view: WebView, url: String) {
                                canGoBack = view.canGoBack()
                                Log.i("SeaMartWebView", "Page finished: $url")
                                view.evaluateJavascript(
                                    """(function(){
                                      if(window.__smAndroidDiagInstalled)return;
                                      window.__smAndroidDiagInstalled=true;
                                      window.print=function(){if(window.SeaMartAndroid){window.SeaMartAndroid.printPage();}};
                                      var runtimeErrors=[];
                                      window.addEventListener('error',function(e){
                                        var msg=(e.message||'JavaScript error')+' @ '+(e.filename||'')+':'+(e.lineno||0);
                                        runtimeErrors.push(msg);
                                        window.__seamartRuntimeError=msg;
                                      });
                                      window.addEventListener('unhandledrejection',function(e){
                                        var msg='Promise: '+String(e.reason&&e.reason.message||e.reason||'unknown');
                                        runtimeErrors.push(msg);
                                        window.__seamartRuntimeError=msg;
                                      });
                                      function diag(){
                                        var view=document.getElementById('view');
                                        var login=document.getElementById('loginroot');
                                        var app=document.querySelector('.app');
                                        var content=document.querySelector('.content');
                                        var mainText=(view?view.innerText:'')||(content?content.innerText:'');
                                        return {
                                          url:location.href,
                                          ready:document.readyState,
                                          menuFunction:typeof window.toggleAppLauncher,
                                          pageFunction:typeof window.page,
                                          viewFound:!!view,
                                          viewLength:view?view.innerHTML.length:-1,
                                          loginLength:login?login.innerHTML.length:-1,
                                          appFound:!!app,
                                          contentFound:!!content,
                                          visibleTextLength:(mainText||'').trim().length,
                                          runtimeError:window.__seamartRuntimeError||'Tidak ada error runtime yang tertangkap'
                                        };
                                      }
                                      setTimeout(function(){
                                        var info=diag();
                                        var login=document.getElementById('loginroot');
                                        var loginText=(login?login.innerText:'').trim();
                                        var hasLogin=!!loginText;
                                        var hasMainContent=info.visibleTextLength>0;
                                        var functionsReady=info.menuFunction==='function'&&info.pageFunction==='function';
                                        if(hasLogin||(hasMainContent&&functionsReady))return;
                                        var panel=document.getElementById('sm-android-diagnostic-panel');
                                        if(!panel){
                                          panel=document.createElement('section');
                                          panel.id='sm-android-diagnostic-panel';
                                          panel.style.cssText='position:fixed;z-index:2147483647;left:12px;right:12px;top:82px;bottom:12px;overflow:auto;background:#fff;color:#173b46;border:2px solid #0b9b82;border-radius:16px;padding:16px;font:13px/1.5 Arial,sans-serif;box-shadow:0 8px 30px #003c3c35';
                                          document.body.appendChild(panel);
                                        }
                                        panel.innerHTML='<h2 style="margin:0 0 8px">SeaMart POS belum selesai dimuat</h2><p style="margin:0 0 10px">Aplikasi berhasil membuka halaman, tetapi konten utama belum tampil. Informasi berikut membantu menemukan penyebabnya.</p><pre id="sm-android-diagnostic-data" style="white-space:pre-wrap;overflow-wrap:anywhere;background:#f2f8f6;padding:10px;border-radius:8px"></pre><button id="sm-android-diagnostic-reload" style="width:100%;padding:13px;border:0;border-radius:9px;background:#087b70;color:white;font-weight:bold">Muat Ulang SeaMart</button>';
                                        var data=document.getElementById('sm-android-diagnostic-data');
                                        if(data)data.textContent=JSON.stringify(diag(),null,2);
                                        document.getElementById('sm-android-diagnostic-reload').onclick=function(){location.reload()};
                                      },6500);
                                    })();""",
                                    null
                                )
                            }
                        }

                        webChromeClient = object : WebChromeClient() {
                            override fun onConsoleMessage(message: android.webkit.ConsoleMessage): Boolean {
                                val line = "${message.message()} -- ${message.sourceId()}:${message.lineNumber()}"
                                when (message.messageLevel()) {
                                    android.webkit.ConsoleMessage.MessageLevel.ERROR -> Log.e("SeaMartWebConsole", line)
                                    android.webkit.ConsoleMessage.MessageLevel.WARNING -> Log.w("SeaMartWebConsole", line)
                                    else -> Log.d("SeaMartWebConsole", line)
                                }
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
