package com.avi.browser

import android.app.Activity
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.ProgressBar
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSession.PermissionDelegate.ContentPermission
import org.mozilla.geckoview.GeckoView

private const val HOME = "https://www.google.com"

/** Only one GeckoRuntime is allowed per process. */
private object Engine {
    private var runtime: GeckoRuntime? = null
    fun get(context: Context): GeckoRuntime =
        runtime ?: GeckoRuntime.create(context.applicationContext).also { runtime = it }
}

class MainActivity : Activity() {
    private lateinit var session: GeckoSession
    private lateinit var geckoView: GeckoView
    private lateinit var address: EditText
    private lateinit var progress: ProgressBar
    private lateinit var back: Button
    private lateinit var forward: Button
    private var canGoBack = false
    private var currentUrl = HOME

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        geckoView = findViewById(R.id.gecko)
        address = findViewById(R.id.address)
        progress = findViewById(R.id.progress)
        back = findViewById(R.id.back)
        forward = findViewById(R.id.forward)
        back.isEnabled = false
        forward.isEnabled = false

        openSession(savedInstanceState?.getString("url") ?: HOME)

        back.setOnClickListener { session.goBack() }
        forward.setOnClickListener { session.goForward() }
        findViewById<Button>(R.id.reload).setOnClickListener { session.reload() }
        address.setOnEditorActionListener { _, actionId, event ->
            val enter = event?.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN
            if (actionId == EditorInfo.IME_ACTION_GO || enter) {
                load(address.text.toString())
                true
            } else false
        }
    }

    private fun openSession(url: String) {
        session = GeckoSession()
        session.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onCanGoBack(session: GeckoSession, value: Boolean) {
                canGoBack = value
                back.isEnabled = value
            }

            override fun onCanGoForward(session: GeckoSession, value: Boolean) {
                forward.isEnabled = value
            }

            override fun onLocationChange(
                session: GeckoSession,
                url: String?,
                perms: MutableList<ContentPermission>,
                hasUserGesture: Boolean
            ) {
                if (url == null || url == "about:blank") return
                currentUrl = url
                if (!address.hasFocus()) address.setText(url)
            }
        }
        session.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onPageStart(session: GeckoSession, url: String) {
                progress.visibility = View.VISIBLE
            }

            override fun onProgressChange(session: GeckoSession, value: Int) {
                progress.progress = value
            }

            override fun onPageStop(session: GeckoSession, success: Boolean) {
                progress.visibility = View.INVISIBLE
            }
        }
        session.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onCrash(session: GeckoSession) = restart()
            override fun onKill(session: GeckoSession) = restart()
        }
        session.open(Engine.get(this))
        geckoView.setSession(session)
        session.loadUri(url)
    }

    private fun restart() {
        geckoView.releaseSession()
        session.close()
        openSession(currentUrl)
    }

    private fun load(input: String) {
        val text = input.trim()
        if (text.isEmpty()) return
        val url = when {
            text.startsWith("http://") || text.startsWith("https://") -> text
            !text.contains(' ') && text.contains('.') -> "https://$text"
            else -> "https://www.google.com/search?q=${Uri.encode(text)}"
        }
        address.clearFocus()
        (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
            .hideSoftInputFromWindow(address.windowToken, 0)
        session.loadUri(url)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("url", currentUrl)
    }

    @Deprecated("Predictive back is disabled in the manifest")
    override fun onBackPressed() {
        if (canGoBack) session.goBack() else super.onBackPressed()
    }

    override fun onDestroy() {
        session.close()
        super.onDestroy()
    }
}
