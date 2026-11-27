package com.molanko.avatargenerator

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.os.Bundle
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import com.molanko.avatargenerator.online.OnlineSkinExtras
import com.molanko.avatargenerator.processing.TextureProcessor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : Activity() {
    private val activityScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private var sourceBitmap: Bitmap? = null
    private var resultBitmap: Bitmap? = null
    private var processJob: Job? = null
    private var isProcessing = false
    private var isSaving = false

    private var outlineMode = 2
    private var outlinePreset = "auto"
    private var bgPreset = "auto"
    private var upscale48 = true
    private var fillBackground = true
    private var scale = 10f
    private var autoAverage = true
    private var averageColorHex = "#808080"
    private var outlineCustomHex = "#000000"
    private var bgCustomHex = "#FFFFFF"

    private lateinit var preview: ImageView
    private lateinit var emptyPreview: TextView
    private lateinit var progress: ProgressBar
    private lateinit var savingStatus: TextView
    private lateinit var saveButton: Button
    private lateinit var regenerateButton: Button
    private lateinit var scaleLabel: TextView
    private lateinit var averageMode: Spinner
    private lateinit var averageColorInput: EditText
    private lateinit var outlineModeSpinner: Spinner
    private lateinit var outlineColorInput: EditText
    private lateinit var bgColorSpinner: Spinner
    private lateinit var bgColorInput: EditText
    private lateinit var upscaleCheckBox: CheckBox
    private lateinit var fillBackgroundCheckBox: CheckBox
    private lateinit var scaleSeekBar: SeekBar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildInterface()
    }

    private fun buildInterface() {
        val scrollView = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            setPadding(dp(16), dp(12), dp(16), dp(24))
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        scrollView.addView(content)

        content.addView(textView(R.string.app_name, 22f, true))
        content.addView(textView(R.string.app_subtitle, 14f, false), marginParams(bottom = 12))

        val previewSize = (resources.displayMetrics.widthPixels - dp(32))
            .coerceAtMost(dp(500)).coerceAtLeast(dp(180))
        val previewFrame = FrameLayout(this).apply {
            setBackgroundColor(Color.rgb(32, 32, 32))
        }
        preview = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            setBackgroundColor(Color.rgb(32, 32, 32))
            visibility = View.GONE
            contentDescription = getString(R.string.result_preview)
        }
        emptyPreview = textView(R.string.select_skin, 18f, true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(16), dp(16), dp(16))
            contentDescription = getString(R.string.select_skin_hint)
        }
        progress = ProgressBar(this, null, android.R.attr.progressBarStyleLarge).apply {
            visibility = View.GONE
        }
        previewFrame.addView(preview, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        ))
        previewFrame.addView(emptyPreview, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        ))
        previewFrame.addView(progress, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.CENTER
        ))
        content.addView(previewFrame, LinearLayout.LayoutParams(previewSize, previewSize).apply {
            bottomMargin = dp(12)
        })

        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        actions.addView(button(R.string.pick_image) {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "image/*"
            }, REQUEST_OPEN_IMAGE)
        }, weightedParams())
        actions.addView(button(R.string.fetch_skin) {
            OnlineSkinExtras.show(this, !isProcessing) { bitmap ->
                sourceBitmap = bitmap
                processCurrentImage()
            }
        }, weightedParams())
        saveButton = button(R.string.save) { requestSave() }
        saveButton.isEnabled = false
        actions.addView(saveButton, weightedParams())
        content.addView(actions, marginParams(bottom = 12))
        savingStatus = textView(R.string.saving_hint, 14f, false).apply {
            visibility = View.GONE
        }
        content.addView(savingStatus, matchWidthParams(bottom = 8))

        val optionsPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        val optionsToggle = Button(this).apply {
            text = getString(R.string.collapse_options)
            setOnClickListener {
                optionsPanel.visibility =
                    if (optionsPanel.visibility == View.VISIBLE) View.GONE else View.VISIBLE
                text = getString(
                    if (optionsPanel.visibility == View.VISIBLE) {
                        R.string.collapse_options
                    } else {
                        R.string.expand_options
                    }
                )
            }
        }
        content.addView(optionsToggle, matchWidthParams(bottom = 8))

        content.addView(optionsPanel, matchWidthParams())

        optionsPanel.addView(sectionTitle(R.string.outline_radius))
        val outlineModes = RadioGroup(this).apply {
            orientation = RadioGroup.HORIZONTAL
        }
        val radiusLabels = listOf(getString(R.string.none), "1", "2")
        radiusLabels.forEachIndexed { index, label ->
            outlineModes.addView(RadioButton(this).apply {
                id = View.generateViewId()
                text = label
                isChecked = index == outlineMode
            }, RadioGroup.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }
        outlineModes.setOnCheckedChangeListener { group, checkedId ->
            val selected = (0 until group.childCount).firstOrNull {
                group.getChildAt(it).id == checkedId
            } ?: return@setOnCheckedChangeListener
            if (outlineMode != selected) {
                outlineMode = selected
                processCurrentImage()
            }
        }
        optionsPanel.addView(outlineModes)

        optionsPanel.addView(sectionTitle(R.string.average_color))
        optionsPanel.addView(textView(R.string.average_color_hint, 13f, false))
        averageMode = spinner(
            listOf(getString(R.string.average_auto), getString(R.string.custom)),
            0
        )
        optionsPanel.addView(averageMode, matchWidthParams(top = 4))
        averageMode.onItemSelectedListener = selectionListener { position ->
            autoAverage = position == 0
            averageColorInput.visibility = if (autoAverage) View.GONE else View.VISIBLE
            processCurrentImage()
        }
        averageColorInput = colorInput(averageColorHex).apply {
            visibility = View.GONE
        }
        optionsPanel.addView(averageColorInput, matchWidthParams(top = 6))
        addPalette(
            optionsPanel,
            listOf(
                "#E53935" to R.string.color_E53935,
                "#1E88E5" to R.string.color_1E88E5,
                "#43A047" to R.string.color_43A047,
                "#FB8C00" to R.string.color_FB8C00,
                "#8E24AA" to R.string.color_8E24AA,
                "#000000" to R.string.color_000000
            )
        ) { color ->
            averageColorHex = color
            averageColorInput.setText(color)
            averageMode.setSelection(1)
            autoAverage = false
            processCurrentImage()
        }
        optionsPanel.addView(button(R.string.apply_custom) {
            normalizeInput(averageColorInput)?.let {
                averageColorHex = it
                autoAverage = false
                averageMode.setSelection(1)
                processCurrentImage()
            } ?: invalidColor()
        }, matchWidthParams(top = 4, bottom = 12))

        optionsPanel.addView(sectionTitle(R.string.outline_color))
        outlineModeSpinner = spinner(
            listOf(
                getString(R.string.auto),
                getString(R.string.auto_darker),
                getString(R.string.auto_lighter),
                getString(R.string.custom)
            ),
            0
        )
        optionsPanel.addView(outlineModeSpinner, matchWidthParams(top = 4))
        outlineModeSpinner.onItemSelectedListener = selectionListener { position ->
            outlinePreset = when (position) {
                1 -> "auto_darker"
                2 -> "auto_lighter"
                3 -> normalizeInput(outlineColorInput) ?: outlineCustomHex
                else -> "auto"
            }
            outlineColorInput.visibility = if (position == 3) View.VISIBLE else View.GONE
            processCurrentImage()
        }
        outlineColorInput = colorInput(outlineCustomHex).apply {
            visibility = View.GONE
        }
        optionsPanel.addView(outlineColorInput, matchWidthParams(top = 6))
        addPalette(optionsPanel, colorPalette()) { color ->
            outlineCustomHex = color
            outlineColorInput.setText(color)
            outlineModeSpinner.setSelection(3)
            outlinePreset = color
            processCurrentImage()
        }
        optionsPanel.addView(button(R.string.apply_custom) {
            normalizeInput(outlineColorInput)?.let {
                outlineCustomHex = it
                outlinePreset = it
                outlineModeSpinner.setSelection(3)
                processCurrentImage()
            } ?: invalidColor()
        }, matchWidthParams(top = 4, bottom = 12))

        optionsPanel.addView(sectionTitle(R.string.bg_color))
        bgColorSpinner = spinner(
            listOf(
                getString(R.string.auto),
                getString(R.string.auto_lighter),
                getString(R.string.auto_darker),
                getString(R.string.custom)
            ),
            0
        )
        optionsPanel.addView(bgColorSpinner, matchWidthParams(top = 4))
        bgColorSpinner.onItemSelectedListener = selectionListener { position ->
            bgPreset = when (position) {
                1 -> "auto_lighter"
                2 -> "auto_darker"
                3 -> normalizeInput(bgColorInput) ?: bgCustomHex
                else -> "auto"
            }
            bgColorInput.visibility = if (position == 3) View.VISIBLE else View.GONE
            processCurrentImage()
        }
        bgColorInput = colorInput(bgCustomHex).apply {
            visibility = View.GONE
        }
        optionsPanel.addView(bgColorInput, matchWidthParams(top = 6))
        addPalette(optionsPanel, colorPalette()) { color ->
            bgCustomHex = color
            bgColorInput.setText(color)
            bgColorSpinner.setSelection(3)
            bgPreset = color
            processCurrentImage()
        }
        optionsPanel.addView(button(R.string.apply_custom) {
            normalizeInput(bgColorInput)?.let {
                bgCustomHex = it
                bgPreset = it
                bgColorSpinner.setSelection(3)
                processCurrentImage()
            } ?: invalidColor()
        }, matchWidthParams(top = 4, bottom = 12))

        upscaleCheckBox = CheckBox(this).apply {
            text = getString(R.string.upscale_48)
            isChecked = upscale48
            setOnCheckedChangeListener { _, checked ->
                upscale48 = checked
                processCurrentImage()
            }
        }
        optionsPanel.addView(upscaleCheckBox)
        fillBackgroundCheckBox = CheckBox(this).apply {
            text = getString(R.string.fill_background)
            isChecked = fillBackground
            setOnCheckedChangeListener { _, checked ->
                fillBackground = checked
                processCurrentImage()
            }
        }
        optionsPanel.addView(fillBackgroundCheckBox)

        scaleLabel = TextView(this).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            gravity = Gravity.CENTER_VERTICAL
            text = getString(R.string.final_scale, scale.toInt())
        }
        optionsPanel.addView(scaleLabel, marginParams(top = 8))
        scaleSeekBar = SeekBar(this).apply {
            max = 49
            progress = scale.toInt() - 1
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                    scale = (progress + 1).toFloat()
                    scaleLabel.text = getString(R.string.final_scale, scale.toInt())
                }

                override fun onStartTrackingTouch(seekBar: SeekBar) = Unit

                override fun onStopTrackingTouch(seekBar: SeekBar) {
                    processCurrentImage()
                }
            })
        }
        optionsPanel.addView(scaleSeekBar, matchWidthParams(bottom = 8))

        regenerateButton = button(R.string.regenerate) { processCurrentImage() }
        regenerateButton.isEnabled = false
        optionsPanel.addView(regenerateButton, matchWidthParams(bottom = 12))
        setContentView(scrollView)
    }

    private fun processCurrentImage() {
        val source = sourceBitmap ?: return
        processJob?.cancel()
        isProcessing = true
        updateProgress()
        val averageColor = if (autoAverage) null else {
            TextureProcessor.parseHexToRgb(averageColorHex)
        }
        processJob = activityScope.launch {
            try {
                val processed = withContext(Dispatchers.Default) {
                    TextureProcessor.processTexture(
                        source,
                        TextureProcessor.ProcessOptions(
                            outlineMode = outlineMode,
                            outlineColor = outlinePreset,
                            bgColor = bgPreset,
                            upscale48 = upscale48,
                            fillBackground = fillBackground,
                            scale = 1f,
                            averageColor = averageColor
                        )
                    )
                }
                resultBitmap = processed
                preview.setImageDrawable(BitmapDrawable(resources, processed).apply {
                    isFilterBitmap = false
                })
                preview.visibility = View.VISIBLE
                emptyPreview.visibility = View.GONE
                saveButton.isEnabled = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Texture processing failed", e)
                Toast.makeText(this@MainActivity, R.string.process_failed, Toast.LENGTH_LONG).show()
            } finally {
                if (isActive) {
                    isProcessing = false
                    updateProgress()
                }
            }
        }
    }

    private fun updateProgress() {
        progress.visibility = if (isProcessing || isSaving) View.VISIBLE else View.GONE
        savingStatus.visibility = if (isSaving) View.VISIBLE else View.GONE
        regenerateButton.isEnabled = sourceBitmap != null && !isProcessing
        saveButton.isEnabled = resultBitmap != null && !isProcessing && !isSaving
    }

    private fun requestSave() {
        if (resultBitmap == null || isSaving) return
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/png"
            putExtra(
                Intent.EXTRA_TITLE,
                "molanko_avatar_${System.currentTimeMillis()}.png"
            )
        }
        startActivityForResult(intent, REQUEST_SAVE_IMAGE)
    }

    @Deprecated("Deprecated in Android 13; KitKat uses the compatible activity result API.")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        when (requestCode) {
            REQUEST_OPEN_IMAGE -> loadImage(uri)
            REQUEST_SAVE_IMAGE -> saveImage(uri)
        }
    }

    private fun loadImage(uri: android.net.Uri) {
        activityScope.launch {
            val bitmap = withContext(Dispatchers.IO) {
                contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            }
            if (bitmap == null) {
                Toast.makeText(this@MainActivity, R.string.load_failed, Toast.LENGTH_SHORT).show()
                return@launch
            }
            sourceBitmap = bitmap
            processCurrentImage()
        }
    }

    private fun saveImage(uri: android.net.Uri) {
        val bitmap = resultBitmap ?: return
        if (isSaving) return
        isSaving = true
        updateProgress()
        activityScope.launch {
            val saved = withContext(Dispatchers.IO) {
                try {
                    val scaled = if (scale <= 1f) bitmap else TextureProcessor.applyScale(bitmap, scale)
                    val output = contentResolver.openOutputStream(uri) ?: return@withContext false
                    try {
                        output.use { scaled.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    } finally {
                        if (scaled !== bitmap) scaled.recycle()
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to save avatar", e)
                    false
                }
            }
            isSaving = false
            updateProgress()
            Toast.makeText(
                this@MainActivity,
                if (saved) R.string.saved_ok else R.string.save_failed,
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun colorInput(value: String): EditText =
        EditText(this).apply {
            setSingleLine(true)
            setText(value)
            hint = getString(R.string.hex_hint)
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
        }

    private fun addPalette(
        parent: LinearLayout,
        colors: List<Pair<String, Int>>,
        onSelected: (String) -> Unit
    ) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        colors.forEach { (hex, label) ->
            row.addView(Button(this).apply {
                text = getString(label)
                setOnClickListener { onSelected(hex) }
            }, LinearLayout.LayoutParams(dp(72), dp(48)))
        }
        val horizontalScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(row)
        }
        parent.addView(horizontalScroll, matchWidthParams(top = 4))
    }

    private fun colorPalette() = listOf(
        "#E53935" to R.string.color_E53935,
        "#1E88E5" to R.string.color_1E88E5,
        "#43A047" to R.string.color_43A047,
        "#FB8C00" to R.string.color_FB8C00,
        "#8E24AA" to R.string.color_8E24AA,
        "#000000" to R.string.color_000000
    )

    private fun normalizeInput(input: EditText): String? {
        val value = input.text.toString().trim()
        if (!isValidHex(value)) return null
        return "#" + value.removePrefix("#").uppercase()
    }

    private fun isValidHex(value: String): Boolean {
        val digits = value.trim().removePrefix("#")
        return digits.length == 6 && digits.all {
            it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F'
        }
    }

    private fun invalidColor() {
        Toast.makeText(this, R.string.hex_hint, Toast.LENGTH_SHORT).show()
    }

    private fun spinner(entries: List<String>, selected: Int): Spinner {
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, entries).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        return Spinner(this).apply {
            this.adapter = adapter
            setSelection(selected)
        }
    }

    private fun selectionListener(onSelected: (Int) -> Unit) =
        object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: android.widget.AdapterView<*>?,
                view: View?,
                position: Int,
                id: Long
            ) {
                onSelected(position)
            }

            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
        }

    private fun textView(resource: Int, sizeSp: Float, bold: Boolean) =
        TextView(this).apply {
            setText(resource)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
            gravity = Gravity.CENTER
        }

    private fun sectionTitle(resource: Int) =
        TextView(this).apply {
            setText(resource)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(0, dp(10), 0, dp(2))
        }

    private fun button(resource: Int, onClick: () -> Unit) =
        Button(this).apply {
            setText(resource)
            setOnClickListener { onClick() }
        }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density + 0.5f).toInt()

    private fun weightedParams(): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginStart = dp(2)
            marginEnd = dp(2)
        }

    private fun matchWidthParams(
        top: Int = 0,
        bottom: Int = 0
    ): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(top)
            bottomMargin = dp(bottom)
        }

    private fun marginParams(bottom: Int = 0, top: Int = 0): LinearLayout.LayoutParams =
        matchWidthParams(top = top, bottom = bottom)

    override fun onDestroy() {
        activityScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "AvatarGenerator"
        private const val REQUEST_OPEN_IMAGE = 1001
        private const val REQUEST_SAVE_IMAGE = 1002
    }
}
