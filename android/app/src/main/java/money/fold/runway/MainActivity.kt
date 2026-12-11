package money.fold.runway

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.work.WorkInfo
import androidx.work.WorkManager
import java.util.UUID
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {
    private lateinit var status: TextView
    private lateinit var refresh: Button
    private lateinit var reconnect: Button
    private val executor = Executors.newSingleThreadExecutor()
    private var workId: UUID? = null
    private val preferences by lazy { getSharedPreferences("runway_connection", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (28 * resources.displayMetrics.density).toInt()
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(pad, pad * 2, pad, pad)
            setBackgroundColor(getColor(R.color.runway_surface))
        }
        layout.addView(TextView(this).apply {
            text = "Runway"; textSize = 30f; setTextColor(getColor(R.color.runway_ink))
        })
        status = TextView(this).apply {
            textSize = 16f; setTextColor(getColor(R.color.runway_muted)); gravity = Gravity.CENTER
            setPadding(0, pad, 0, pad)
        }
        layout.addView(status)
        refresh = Button(this).apply {
            text = "Refresh now"
            setOnClickListener { sync(force = true) }
        }
        layout.addView(refresh)
        reconnect = Button(this).apply {
            text = "Reconnect Fold"
            setOnClickListener { connectFold() }
        }
        layout.addView(reconnect)
        layout.addView(TextView(this).apply {
            text = "If Fold access expires, reconnect here and complete the phone verification in your browser. Then return to Runway. Your last saved values are kept if a refresh fails."
            textSize = 14f; setTextColor(getColor(R.color.runway_muted))
            setPadding(0, pad, 0, 0)
        })
        setContentView(layout)
        savedInstanceState?.getString("workId")?.let { observe(UUID.fromString(it)) }
    }

    override fun onResume() {
        super.onResume()
        if (workId == null) {
            val returning = preferences.getBoolean("connecting", false)
            preferences.edit().remove("connecting").apply()
            sync(force = returning)
        }
    }

    private fun render(message: String? = null) {
        val state = RunwayStore.read(this)
        status.text = listOfNotNull(state.syncedAt, if (state.stale) "Saved data is over 48 hours old. Refresh now; reconnect Fold if refreshing keeps failing." else null, message ?: state.error).joinToString("\n\n")
    }

    private fun sync(force: Boolean) {
        observe(RunwayWidgetProvider.enqueue(this, force))
    }

    private fun observe(id: UUID) {
        workId = id
        refresh.isEnabled = false
        reconnect.isEnabled = false
        render("Waiting for internet / refreshing…")
        val progress = WorkManager.getInstance(this).getWorkInfoByIdLiveData(id)
        progress.observe(this) { info ->
            if (info == null) return@observe
            if (info.state.isFinished) {
                workId = null
                refresh.isEnabled = true
                reconnect.isEnabled = true
                render(if (info.state == WorkInfo.State.CANCELLED) "Refresh cancelled. Try again." else null)
                progress.removeObservers(this)
            }
        }
    }

    private fun connectFold() {
        refresh.isEnabled = false
        reconnect.isEnabled = false
        render("Opening Fold sign-in…")
        executor.execute {
            try {
                val url = RunwayApi.request("/oauth/start", post = true).getString("authorizationUrl")
                check(RunwayApi.isFoldAuthorizationUrl(url)) { "Unexpected sign-in address. Please try again later." }
                runOnUiThread {
                    if (isDestroyed || isFinishing) return@runOnUiThread
                    try {
                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        preferences.edit().putBoolean("connecting", true).apply()
                        render("Complete Fold sign-in in your browser, then return here.")
                    } catch (_: android.content.ActivityNotFoundException) {
                        render("Install or enable a browser to reconnect Fold.")
                    }
                    refresh.isEnabled = true
                    reconnect.isEnabled = true
                }
            } catch (_: Exception) {
                runOnUiThread {
                    if (isDestroyed || isFinishing) return@runOnUiThread
                    refresh.isEnabled = true
                    reconnect.isEnabled = true
                    render("Could not open Fold sign-in. Check your connection and try again.")
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        workId?.let { outState.putString("workId", it.toString()) }
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        executor.shutdownNow()
        super.onDestroy()
    }
}
