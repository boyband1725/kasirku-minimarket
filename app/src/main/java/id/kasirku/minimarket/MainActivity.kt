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
                                view.evaluateJavascript(
                                    """(function(){
                                      if(window.__smAndroidRecoveryInstalled)return;
                                      window.__smAndroidRecoveryInstalled=true;
                                      window.print=function(){if(window.SeaMartAndroid)window.SeaMartAndroid.printPage();};
                                      var lastError='Belum ada error JavaScript yang tertangkap';
                                      window.addEventListener('error',function(e){lastError=(e.message||'JavaScript error')+' @ '+(e.filename||'')+':'+(e.lineno||0);});
                                      window.addEventListener('unhandledrejection',function(e){lastError='Promise: '+String(e.reason&&e.reason.message||e.reason||'unknown');});
                                      function state(){
                                        var v=document.getElementById('view'),l=document.getElementById('loginroot'),a=document.querySelector('.app');
                                        return {url:location.href,ready:document.readyState,viewExists:!!v,viewText:v?(v.innerText||'').trim().slice(0,300):'',viewHtmlLength:v?(v.innerHTML||'').length:-1,loginText:l?(l.innerText||'').trim().slice(0,300):'',loginHtmlLength:l?(l.innerHTML||'').length:-1,appDisplay:a?getComputedStyle(a).display:'missing',showLogin:typeof window.showLogin,page:typeof window.page,error:lastError};
                                      }
                                      function showDiagnostic(info){
                                        var p=document.getElementById('sm-android-diagnostic-panel');
                                        if(!p){p=document.createElement('section');p.id='sm-android-diagnostic-panel';document.body.appendChild(p);}
                                        p.style.cssText='position:fixed;z-index:2147483647;inset:78px 10px 10px;overflow:auto;background:#fff;color:#173b46;border:2px solid #0b9b82;border-radius:16px;padding:16px;font:13px/1.5 Arial,sans-serif;box-shadow:0 8px 30px #003c3c35';
                                        p.innerHTML='<h2>SeaMart POS belum tampil</h2><p>Pemulihan otomatis tidak menemukan halaman login atau konten dashboard.</p><pre style="white-space:pre-wrap;overflow-wrap:anywhere;background:#f2f8f6;padding:10px;border-radius:8px"></pre><button id="sm-retry" style="width:100%;padding:13px;background:#087b70;color:white;border:0;border-radius:9px">Muat Ulang SeaMart</button>';
                                        p.querySelector('pre').textContent=JSON.stringify(info,null,2);
                                        p.querySelector('#sm-retry').onclick=function(){location.reload();};
                                      }
                                      setTimeout(function(){
                                        var s=state(),login=document.getElementById('loginroot'),v=document.getElementById('view');
                                        var loginVisible=!!(login&&(login.innerText||'').trim());
                                        var contentVisible=!!(v&&(v.innerText||'').trim());
                                        if(loginVisible||contentVisible)return;
                                        // Recovery: if the app shell rendered but initialization did not show a login form,
                                        // force the existing SeaMart login UI instead of leaving a blank workspace.
                                        if(typeof window.showLogin==='function'){
                                          try{window.showLogin();}catch(e){lastError='showLogin failed: '+(e.message||e);}
                                        }
                                        setTimeout(function(){
                                          var l=document.getElementById('loginroot'),loginNow=!!(l&&(l.innerText||'').trim());
                                          var v2=document.getElementById('view'),contentNow=!!(v2&&(v2.innerText||'').trim());
                                          if(!loginNow&&!contentNow)showDiagnostic(state());
                                        },1200);
                                      },3500);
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
