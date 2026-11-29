package com.example.smartalarm

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.*
import java.util.Calendar
import java.util.Locale

class MainActivity : Activity() {
    private val bg = Color.rgb(15, 18, 28)
    private val panel = Color.rgb(29, 34, 48)
    private val accent = Color.rgb(117, 143, 255)
    private val text = Color.WHITE
    private val muted = Color.rgb(174, 183, 202)
    private lateinit var list: LinearLayout

    private var editingId: Int? = null
    private var selectedSoundUri: String? = null
    private var selectedSoundLabel = "صدای پیش‌فرض گوشی"
    private var soundLabelView: TextView? = null
    private var editorDialog: AlertDialog? = null
    private var timePicker: TimePicker? = null
    private var titleInput: EditText? = null
    private var dayChecks = mutableListOf<CheckBox>()
    private var durationSpinner: Spinner? = null
    private var customDuration: EditText? = null

    private val weekdayNames = listOf("یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنجشنبه", "جمعه", "شنبه")
    private val weekdayValues = listOf(
        Calendar.SUNDAY, Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY,
        Calendar.THURSDAY, Calendar.FRIDAY, Calendar.SATURDAY
    )
    private val durationOptions = listOf("۵ ثانیه", "۱۰ ثانیه", "۳۰ ثانیه", "۶۰ ثانیه", "۱۲۰ ثانیه", "۳۰۰ ثانیه", "زمان دلخواه")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        window.decorView.systemUiVisibility = 0
        buildScreen()
        requestNotificationPermission()
        refreshList()
        maybeAskExactAlarmPermission()
    }

    override fun onResume() {
        super.onResume()
        // Re-register alarms after returning from the exact-alarm permission screen.
        AlarmScheduler.scheduleAll(this)
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
            setPadding(dp(20), dp(24), dp(20), dp(16))
        }
        val header = TextView(this).apply {
            text = "Smart Alarm"
            textSize = 28f
            setTextColor(text)
            gravity = Gravity.CENTER_VERTICAL
        }
        val subtitle = TextView(this).apply {
            text = "آلارم‌های شخصی با زمان پخش قابل تنظیم"
            textSize = 14f
            setTextColor(muted)
            setPadding(0, dp(6), 0, dp(18))
        }
        val add = Button(this).apply {
            text = "＋  افزودن آلارم"
            setTextColor(Color.WHITE)
            setBackgroundTintList(android.content.res.ColorStateList.valueOf(accent))
            setOnClickListener { showEditor(null) }
        }
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val scroll = ScrollView(this).apply { addView(list) }
        root.addView(header)
        root.addView(subtitle)
        root.addView(add, LinearLayout.LayoutParams(-1, dp(52)))
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }

    private fun refreshList() {
        list.removeAllViews()
        val items = AlarmStore.getAll(this).sortedWith(compareBy<AlarmItem> { it.hour }.thenBy { it.minute })
        if (items.isEmpty()) {
            val empty = TextView(this).apply {
                text = "هنوز آلارمی نساخته‌اید.\nبرای شروع، «افزودن آلارم» را بزنید."
                setTextColor(muted)
                textSize = 16f
                gravity = Gravity.CENTER
                setPadding(0, dp(60), 0, dp(40))
            }
            list.addView(empty)
        }
        items.forEach { item ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(16), dp(14), dp(16), dp(12))
                setBackgroundColor(panel)
            }
            val top = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val time = TextView(this).apply {
                text = String.format(Locale.getDefault(), "%02d:%02d", item.hour, item.minute)
                textSize = 30f
                setTextColor(text)
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            }
            val toggle = Switch(this).apply {
                isChecked = item.enabled
                setOnCheckedChangeListener { _, checked ->
                    updateItem(item.copy(enabled = checked))
                }
            }
            top.addView(time)
            top.addView(toggle)
            val detail = TextView(this).apply {
                text = "${item.title}  •  ${daysSummary(item.days)}\nمدت پخش: ${item.durationSeconds} ثانیه  •  ${item.soundLabel}"
                textSize = 12f
                setTextColor(muted)
                setPadding(0, dp(5), 0, dp(8))
            }
            val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            val edit = Button(this).apply {
                text = "ویرایش"
                setOnClickListener { showEditor(item) }
            }
            val delete = Button(this).apply {
                text = "حذف"
                setOnClickListener {
                    AlertDialog.Builder(this@MainActivity)
                        .setMessage("این آلارم حذف شود؟")
                        .setNegativeButton("انصراف", null)
                        .setPositiveButton("حذف") { _, _ ->
                            AlarmScheduler.cancel(this@MainActivity, item.id)
                            val all = AlarmStore.getAll(this@MainActivity).filterNot { it.id == item.id }
                            AlarmStore.saveAll(this@MainActivity, all)
                            refreshList()
                        }.show()
                }
            }
            actions.addView(edit)
            actions.addView(delete)
            card.addView(top)
            card.addView(detail)
            card.addView(actions)
            val lp = LinearLayout.LayoutParams(-1, -2)
            lp.bottomMargin = dp(12)
            list.addView(card, lp)
        }
    }

    private fun showEditor(existing: AlarmItem?) {
        editingId = existing?.id
        selectedSoundUri = existing?.soundUri
        selectedSoundLabel = existing?.soundLabel ?: "صدای پیش‌فرض گوشی"
        dayChecks = mutableListOf()

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(8), dp(18), dp(8))
        }
        val scroll = ScrollView(this).apply { addView(content) }

        content.addView(label("عنوان آلارم"))
        titleInput = EditText(this).apply {
            setText(existing?.title ?: "آلارم")
            setTextColor(text)
            setHintTextColor(muted)
            setSingleLine()
            setBackgroundColor(panel)
        }
        content.addView(titleInput, matchWrap())

        val now = Calendar.getInstance()
        content.addView(label("ساعت"))
        timePicker = TimePicker(this).apply {
            setIs24HourView(true)
            hour = existing?.hour ?: now.get(Calendar.HOUR_OF_DAY)
            minute = existing?.minute ?: now.get(Calendar.MINUTE)
        }
        content.addView(timePicker)

        content.addView(label("تکرار در روزهای هفته"))
        val daysGrid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        for (rowStart in listOf(0, 3, 6)) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            for (i in rowStart until minOf(rowStart + 3, weekdayNames.size)) {
                val check = CheckBox(this).apply {
                    text = weekdayNames[i]
                    setTextColor(text)
                    isChecked = existing?.days?.contains(weekdayValues[i]) ?: true
                    buttonTintList = android.content.res.ColorStateList.valueOf(accent)
                }
                dayChecks.add(check)
                row.addView(check, LinearLayout.LayoutParams(0, -2, 1f))
            }
            daysGrid.addView(row)
        }
        content.addView(daysGrid)

        content.addView(label("مدت پخش صدا"))
        durationSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, durationOptions)
            val secs = existing?.durationSeconds ?: 30
            val idx = when (secs) {
                5 -> 0; 10 -> 1; 30 -> 2; 60 -> 3; 120 -> 4; 300 -> 5
                else -> 6
            }
            setSelection(idx)
        }
        content.addView(durationSpinner)
        customDuration = EditText(this).apply {
            hint = "تعداد ثانیه دلخواه (۱ تا ۳۶۰۰)"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            setTextColor(text)
            setHintTextColor(muted)
            setBackgroundColor(panel)
            val secs = existing?.durationSeconds ?: 30
            if (secs !in listOf(5, 10, 30, 60, 120, 300)) setText(secs.toString())
        }
        content.addView(customDuration, matchWrap())

        content.addView(label("صدای آلارم"))
        soundLabelView = TextView(this).apply {
            text = selectedSoundLabel
            setTextColor(muted)
            textSize = 13f
            setPadding(0, dp(4), 0, dp(8))
        }
        content.addView(soundLabelView)
        val soundButtons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val systemSound = Button(this).apply {
            text = "صدای گوشی"
            setOnClickListener { chooseSystemSound() }
        }
        val fileSound = Button(this).apply {
            text = "انتخاب فایل"
            setOnClickListener { chooseAudioFile() }
        }
        soundButtons.addView(systemSound, LinearLayout.LayoutParams(0, -2, 1f))
        soundButtons.addView(fileSound, LinearLayout.LayoutParams(0, -2, 1f))
        content.addView(soundButtons)

        editorDialog = AlertDialog.Builder(this)
            .setTitle(if (existing == null) "آلارم جدید" else "ویرایش آلارم")
            .setView(scroll)
            .setNegativeButton("انصراف", null)
            .setPositiveButton("ذخیره", null)
            .create()
        editorDialog?.setOnShowListener {
            editorDialog?.getButton(AlertDialog.BUTTON_POSITIVE)?.setOnClickListener {
                saveEditor(existing)
            }
        }
        editorDialog?.show()
    }

    private fun chooseSystemSound() {
        val intent = Intent("android.intent.action.RINGTONE_PICKER").apply {
            putExtra("android.intent.extra.ringtone.TYPE", 4)
            putExtra("android.intent.extra.ringtone.SHOW_SILENT", false)
            putExtra("android.intent.extra.ringtone.SHOW_DEFAULT", true)
            putExtra("android.intent.extra.ringtone.TITLE", "انتخاب صدای آلارم")
            selectedSoundUri?.let { putExtra("android.intent.extra.ringtone.EXISTING_URI", Uri.parse(it)) }
        }
        try {
            startActivityForResult(intent, REQUEST_RINGTONE)
        } catch (_: Exception) {
            Toast.makeText(this, "انتخاب صدای گوشی در این دستگاه پشتیبانی نشد.", Toast.LENGTH_LONG).show()
        }
    }

    private fun chooseAudioFile() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "audio/*"
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        startActivityForResult(intent, REQUEST_FILE)
    }

    @Deprecated("Handled for broad Android compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data == null) return
        when (requestCode) {
            REQUEST_RINGTONE -> {
                val uri = data.getParcelableExtra<Uri>("android.intent.extra.ringtone.PICKED_URI")
                selectedSoundUri = uri?.toString()
                selectedSoundLabel = if (uri == null) "صدای پیش‌فرض گوشی" else "صدای انتخاب‌شده از گوشی"
            }
            REQUEST_FILE -> {
                val uri = data.data ?: return
                try {
                    contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                } catch (_: Exception) {}
                selectedSoundUri = uri.toString()
                selectedSoundLabel = uri.lastPathSegment?.substringAfterLast('/') ?: "فایل صوتی"
            }
        }
        soundLabelView?.text = selectedSoundLabel
    }

    private fun saveEditor(existing: AlarmItem?) {
        val tp = timePicker ?: return
        val chosenDays = dayChecks.mapIndexedNotNull { index, check ->
            if (check.isChecked) weekdayValues[index] else null
        }
        if (chosenDays.isEmpty()) {
            Toast.makeText(this, "حداقل یک روز هفته را انتخاب کنید.", Toast.LENGTH_SHORT).show()
            return
        }
        val spinnerIndex = durationSpinner?.selectedItemPosition ?: 2
        val preset = listOf(5, 10, 30, 60, 120, 300)
        val duration = if (spinnerIndex == 6) {
            customDuration?.text?.toString()?.toIntOrNull() ?: 0
        } else preset[spinnerIndex]
        if (duration !in 1..3600) {
            Toast.makeText(this, "مدت پخش باید بین ۱ تا ۳۶۰۰ ثانیه باشد.", Toast.LENGTH_SHORT).show()
            return
        }
        val oldItems = AlarmStore.getAll(this)
        val id = existing?.id ?: (oldItems.maxOfOrNull { it.id } ?: 1000) + 1
        val item = AlarmItem(
            id = id,
            hour = tp.hour,
            minute = tp.minute,
            days = chosenDays,
            enabled = existing?.enabled ?: true,
            title = titleInput?.text?.toString()?.trim().takeUnless { it.isNullOrBlank() } ?: "آلارم",
            soundUri = selectedSoundUri,
            soundLabel = selectedSoundLabel,
            durationSeconds = duration
        )
        val updated = oldItems.filterNot { it.id == id }.toMutableList().apply { add(item) }
        AlarmStore.saveAll(this, updated)
        val exactScheduled = AlarmScheduler.schedule(this, item)
        if (!exactScheduled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Toast.makeText(
                this,
                "دسترسی آلارم دقیق فعال نیست؛ آلارم به‌صورت تقریبی زمان‌بندی شد. از تنظیمات «Alarms & reminders» را فعال کنید.",
                Toast.LENGTH_LONG
            ).show()
        }
        editorDialog?.dismiss()
        refreshList()
    }

    private fun updateItem(item: AlarmItem) {
        val all = AlarmStore.getAll(this).map { if (it.id == item.id) item else it }
        AlarmStore.saveAll(this, all)
        if (item.enabled) AlarmScheduler.schedule(this, item) else AlarmScheduler.cancel(this, item.id)
        refreshList()
    }

    private fun maybeAskExactAlarmPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = getSystemService(ALARM_SERVICE) as android.app.AlarmManager
            if (!manager.canScheduleExactAlarms()) {
                AlertDialog.Builder(this)
                    .setTitle("اجازه آلارم دقیق")
                    .setMessage("برای اجرای آلارم در ساعت دقیق، دسترسی «Alarms & reminders» را فعال کنید.")
                    .setNegativeButton("بعداً", null)
                    .setPositiveButton("تنظیم دسترسی") { _, _ ->
                        try {
                            startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                data = Uri.parse("package:$packageName")
                            })
                        } catch (_: Exception) {}
                    }.show()
            }
        }
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 501)
        }
    }

    private fun daysSummary(days: List<Int>): String {
        if (days.size == 7) return "هر روز"
        return days.sorted().joinToString("، ") { day ->
            weekdayNames[weekdayValues.indexOf(day)]
        }
    }

    private fun label(value: String) = TextView(this).apply {
        text = value
        setTextColor(text)
        textSize = 14f
        setPadding(0, dp(14), 0, dp(5))
    }

    private fun matchWrap() = LinearLayout.LayoutParams(-1, -2).apply {
        bottomMargin = dp(4)
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    companion object {
        private const val REQUEST_RINGTONE = 701
        private const val REQUEST_FILE = 702
    }
}
