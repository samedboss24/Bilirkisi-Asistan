package tr.bilirkisi.takip
import android.content.Intent
import android.content.ClipData
import android.content.ClipboardManager
import android.net.Uri
import android.os.*
import android.provider.Settings
import android.view.View
import android.webkit.*
import android.widget.Toast
import android.app.AlertDialog
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import java.io.File
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat as I

class MainActivity : TauriActivity() {
  private var web: WebView? = null
  private var backReady = false
  private val camera = registerForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
    collect(ok)
  }
  // Kamera önce uygulamanın önbelleğine yazar; sonra dosyanın klasörüne kopyalanır.
  // Hedef kalıcı saklanır: Android uygulamayı kamera açıkken kapatırsa fotoğraf kaybolmaz.
  private fun temp() = File(cacheDir, "foto.jpg")
  private fun prefs() = getSharedPreferences("foto", MODE_PRIVATE)
  private fun collect(ok: Boolean) {
    val rel = prefs().getString("hedef", null) ?: return
    safe {
      if (temp().length() > 0) {
        temp().copyTo(file(rel), overwrite = true)
        temp().delete()
        prefs().edit().remove("hedef").apply()
        web?.evaluateJavascript("window.fotoOk && window.fotoOk()", null)
      } else if (ok) Toast.makeText(this, "Kamera fotoğrafı kaydetmedi", Toast.LENGTH_LONG).show()
    }
  }
  private fun file(rel: String) = File("/storage/emulated/0/Documents/BilirkisiTakip", rel)
  private fun uri(f: File) = FileProvider.getUriForFile(this, "$packageName.fileprovider", f)
  private fun safe(job: () -> Unit) = runOnUiThread {
    try { job() } catch (e: Exception) { Toast.makeText(this, "Açılamadı: ${e.message}", Toast.LENGTH_LONG).show() }
  }
  inner class Bridge {
    @JavascriptInterface fun open(rel: String) { safe {
      val f = file(rel)
      val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(f.extension.lowercase()) ?: "*/*"
      startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri(f), mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    } }
    @JavascriptInterface fun photo(rel: String) { safe {
      file(rel).parentFile?.mkdirs()
      temp().delete()
      prefs().edit().putString("hedef", rel).commit()
      camera.launch(uri(temp()))
    } }
    @JavascriptInterface fun tkgm(info: String, url: String) { safe {
      val app = packageManager.getLaunchIntentForPackage("com.tkgm.parselsorgu")
      if (app != null) {
        (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("parsel", info))
        Toast.makeText(this@MainActivity, "Kopyalandı: $info", Toast.LENGTH_LONG).show()
        startActivity(app)
      } else startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } }
  }
  override fun onWebViewCreate(webView: WebView) {
    web = webView
    if (temp().length() > 0) collect(false)
    webView.addJavascriptInterface(Bridge(), "Yerel")
  }
  override fun onWindowFocusChanged(hasFocus: Boolean) {
    super.onWindowFocusChanged(hasFocus)
    if (backReady) return
    backReady = true
    onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
      override fun handleOnBackPressed() {
        AlertDialog.Builder(this@MainActivity).setMessage("Uygulamadan çıkmak istiyor musunuz?")
          .setPositiveButton("Evet") { _, _ -> finish() }.setNegativeButton("Hayır", null).show()
      }
    })
  }
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    // durum çubuğu, gezinme çubuğu ve klavye kadar boşluk bırak
    ViewCompat.setOnApplyWindowInsetsListener(findViewById<View>(android.R.id.content)) { v, w ->
      val b = w.getInsets(I.Type.systemBars() or I.Type.ime() or I.Type.displayCutout())
      v.setPadding(b.left, b.top, b.right, b.bottom)
      I.CONSUMED
    }
    if (Build.VERSION.SDK_INT >= 30 && !Environment.isExternalStorageManager())
      startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName")))
  }
}
