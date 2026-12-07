package app.saqr.bardemo

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout

// ponytail: throwaway demo of the long-bar MIDDLE region (x 1500-3450 of display 2); left stays transparent for the car's numbers.
class BarActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = FrameLayout(this).apply { setBackgroundColor(Color.TRANSPARENT) }
        val map = WebView(this).apply {
            setBackgroundColor(Color.rgb(32, 44, 70))
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            webViewClient = WebViewClient()
            loadUrl("https://www.openstreetmap.org/export/embed.html?bbox=46.55%2C24.70%2C46.80%2C24.78&layer=mapnik")
        }
        val x = intent.getIntExtra("x", 1500); val w = intent.getIntExtra("w", 1950)
        root.addView(map, FrameLayout.LayoutParams(w, FrameLayout.LayoutParams.MATCH_PARENT).apply { leftMargin = x })
        setContentView(root)
    }
}
