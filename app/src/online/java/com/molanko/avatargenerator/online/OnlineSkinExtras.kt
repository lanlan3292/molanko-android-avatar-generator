package com.molanko.avatargenerator.online

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Bitmap
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import com.molanko.avatargenerator.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

object OnlineSkinExtras {
    fun show(
        activity: Activity,
        enabled: Boolean = true,
        onSkinLoaded: (Bitmap) -> Unit
    ) {
        if (!enabled) return

        val input = EditText(activity).apply {
            setSingleLine(true)
            hint = activity.getString(R.string.fetch_skin_label)
        }
        val status = TextView(activity).apply {
            text = activity.getString(R.string.fetch_skin_hint)
        }
        val progress = ProgressBar(activity).apply {
            visibility = View.GONE
        }
        val content = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            val padding = (20 * resources.displayMetrics.density + 0.5f).toInt()
            setPadding(padding, padding, padding, 0)
            addView(status)
            addView(input)
            addView(progress)
        }

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        var fetchJob: Job? = null
        val dialog = AlertDialog.Builder(activity)
            .setTitle(R.string.fetch_skin_title)
            .setView(content)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.fetch_action, null)
            .create()

        dialog.setOnDismissListener {
            fetchJob?.cancel()
            scope.cancel()
        }
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val query = input.text.toString().trim()
                if (query.isEmpty()) {
                    status.setText(R.string.fetch_empty)
                    return@setOnClickListener
                }

                fetchJob?.cancel()
                input.isEnabled = false
                progress.visibility = View.VISIBLE
                status.setText(R.string.fetching)
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled = false

                fetchJob = scope.launch {
                    try {
                        val result = MojangSkinFetcher.fetch(query)
                        onSkinLoaded(result.bitmap)
                        val label = result.resolvedName ?: result.uuid
                        Toast.makeText(
                            activity,
                            activity.getString(R.string.fetch_ok, label),
                            Toast.LENGTH_SHORT
                        ).show()
                        dialog.dismiss()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: MojangSkinFetcher.FetchError) {
                        status.setText(
                            when (e) {
                                is MojangSkinFetcher.FetchError.InvalidInput -> R.string.fetch_invalid
                                is MojangSkinFetcher.FetchError.PlayerNotFound -> R.string.fetch_not_found
                                is MojangSkinFetcher.FetchError.NoSkin -> R.string.fetch_no_skin
                                is MojangSkinFetcher.FetchError.Network -> R.string.fetch_network
                                is MojangSkinFetcher.FetchError.RateLimited -> R.string.fetch_rate_limited
                                is MojangSkinFetcher.FetchError.ServerError -> R.string.fetch_server_error
                            }
                        )
                    } catch (e: Exception) {
                        status.setText(R.string.fetch_network)
                        android.util.Log.e("MojangSkin", "Unexpected skin fetch failure", e)
                    } finally {
                        if (dialog.isShowing) {
                            input.isEnabled = true
                            progress.visibility = View.GONE
                            dialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled = true
                        }
                    }
                }
            }
        }
        dialog.show()
    }
}
