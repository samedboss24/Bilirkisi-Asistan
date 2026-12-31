package tr.bilirkisi.takip
import android.content.Intent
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
  private var shot: File? = null
  private var backReady = false
  private val camera = registerForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
    if (!ok && shot?.length() == 0L) shot?.delete()
    web?.evaluateJavascript("window.fotoOk && window.fotoOk()", null)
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
      val f = file(rel); f.parentFile?.mkdirs(); shot = f
      camera.launch(uri(f))
    } }
  }
  override fun onWebViewCreate(webView: WebView) {
    web = webView
    webView.addJavascriptInterface(Bridge(), "Yerel")
  }
  override fun onWindowFocusChanged(hasFocus: Boolean) {
    super.onWindowFocusChanged(hasFocus)
    if (backReady) return
    backReady = true
    onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
      override fun handleOnBackPressed() {
        AlertDialog.Builder(this@MainActivity).setMessage("Uygulamadan çıkmak istiyor musunuz?")
          .setPositiveButton("Çık") { _, _ -> finish() }.setNegativeButton("Vazgeç", null).show()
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
