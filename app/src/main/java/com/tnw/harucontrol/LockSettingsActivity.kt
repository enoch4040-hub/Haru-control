package com.tnw.harucontrol

import android.Manifest
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputType
import android.text.InputType.TYPE_CLASS_NUMBER
import android.util.TypedValue
import android.view.Gravity
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton

/**
 * Placelock settings: 4-step permission onboarding, place registration (Wi-Fi SSID or
 * current location + radius), today's forced homework, emergency unlock info and the
 * editable app whitelist.
 */
class LockSettingsActivity : AppCompatActivity() {

    private lateinit var statusText: TextView
    private lateinit var emergencyText: TextView
    private lateinit var permBox: LinearLayout
    private lateinit var placesBox: LinearLayout
    private lateinit var appListBox: LinearLayout
    private lateinit var ssidInput: EditText
    private lateinit var radiusInput: EditText
    private lateinit var homeworkSwitch: Switch
    private lateinit var homeworkNote: TextView
    private lateinit var placelockSwitch: Switch
    private lateinit var pledgeBtn: MaterialButton
    private lateinit var placeStatus: TextView
    private lateinit var remoteUrlInput: EditText
    private lateinit var remoteNote: TextView

    private val handler = Handler(Looper.getMainLooper())

    private val permLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        refreshPermissions()
        refreshStatus()
    }

    private val ticker = object : Runnable {
        override fun run() {
            refreshStatus()
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val scroll = ScrollView(this)
        scroll.setBackgroundColor(C.BG)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(40))
        }
        scroll.addView(root)
        setContentView(scroll)

        root.addView(textView("Placelock 설정", 22f, true))
        root.addView(
            textView("하루 통제실 · TNW경영아카데미 2027 세무사 객관식반 공용", 13f, false, C.SUB),
            matchWrap(topDp = 4)
        )

        // Status card
        val statusCard = card()
        statusText = textView("", 15f, true, C.INK, 1.4f)
        emergencyText = textView("", 14f, false, C.SUB, 1.4f)
        statusCard.addView(statusText)
        statusCard.addView(emergencyText, matchWrap(topDp = 6))
        root.addView(statusCard, matchWrap(topDp = 14))

        // 0. Remote dashboard URL (auto-update)
        val remoteCard = addSection(root, "0. 원격 대시보드 (자동 업데이트)")
        remoteCard.addView(
            textView(
                "앱을 열 때 이 주소에서 최신 '하루 통제실' 페이지를 불러옵니다. 비워 두면 앱에 내장된 페이지를 사용합니다. " +
                    "오프라인·네트워크 오류·시간 초과(12초) 때는 자동으로 내장 페이지로 열립니다. " +
                    "잠금 자동 동기화(브리지)는 https://enoch4040-hub.github.io/ 주소에서만 연결됩니다.",
                13f, false, C.SUB, 1.4f
            )
        )
        remoteUrlInput = EditText(this).apply {
            hint = Prefs.DEFAULT_REMOTE_URL
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            setSingleLine(true)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setTextColor(C.INK)
            setHintTextColor(C.SUB)
            setBackground(roundBg(C.BG, 10f, C.LINE))
            setPadding(dp(10), dp(10), dp(10), dp(10))
            setText(Prefs.getRemoteUrl(this@LockSettingsActivity))
        }
        remoteCard.addView(remoteUrlInput, matchWrap(topDp = 12))

        val remoteRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val saveRemoteBtn = smallButton("저장")
        saveRemoteBtn.setOnClickListener { saveRemoteUrl(reload = false) }
        val resetRemoteBtn = smallButton("기본값 복원")
        resetRemoteBtn.setOnClickListener { restoreDefaultRemoteUrl() }
        remoteRow.addView(saveRemoteBtn, rowLp(0))
        remoteRow.addView(resetRemoteBtn, rowLp(8))
        remoteCard.addView(remoteRow, matchWrap(topDp = 8))

        val refreshBtn = button("🔄 지금 새로고침", filled = true)
        refreshBtn.setOnClickListener { saveRemoteUrl(reload = true) }
        remoteCard.addView(refreshBtn, matchWrap(topDp = 8))

        remoteNote = textView("", 13f, false, C.SUB, 1.4f)
        remoteCard.addView(remoteNote, matchWrap(topDp = 8))

        // 1. Permissions
        val permCard = addSection(root, "1. 권한 온보딩 (필수 4가지)")
        permBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        permCard.addView(permBox)

        // 2. Placelock places
        val placeCard = addSection(root, "2. 장소 잠금 (Placelock)")
        placelockSwitch = Switch(this).apply {
            text = "Placelock 사용"
            textSize = 16f
            setTextColor(C.INK)
        }
        placelockSwitch.setOnClickListener {
            Prefs.setPlacelockEnabled(this, placelockSwitch.isChecked)
            syncMonitor()
            refreshStatus()
            refreshPermissions()
        }
        placeCard.addView(placelockSwitch)
        placeCard.addView(
            textView(
                "등록한 Wi-Fi에 연결되어 있거나 등록한 위치의 반경 안에 있고, 오늘의 강제 숙제가 미완료일 때만 잠깁니다. " +
                    "오늘의 강제 숙제를 모두 완료하면 즉시 풀립니다.",
                13f, false, C.SUB
            ),
            matchWrap(topDp = 4)
        )

        ssidInput = EditText(this).apply {
            hint = "Wi-Fi 이름(SSID)"
            inputType = InputType.TYPE_CLASS_TEXT
            setSingleLine(true)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setTextColor(C.INK)
            setHintTextColor(C.SUB)
            setBackground(roundBg(C.BG, 10f, C.LINE))
            setPadding(dp(10), dp(10), dp(10), dp(10))
        }
        placeCard.addView(ssidInput, matchWrap(topDp = 12))

        val wifiRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val addInputBtn = smallButton("입력한 SSID 추가")
        addInputBtn.setOnClickListener {
            addWifiPlace(ssidInput.text?.toString() ?: "")
            ssidInput.setText("")
        }
        val currentWifiBtn = smallButton("현재 Wi-Fi로 추가")
        currentWifiBtn.setOnClickListener {
            val ssid = PlaceDetector.currentSsid(this)
            if (ssid.isNullOrBlank()) {
                toast("현재 Wi-Fi 이름을 읽지 못했습니다. 위치 권한을 허용하고 Wi-Fi에 연결된 상태에서 다시 시도해 주세요.")
            } else {
                addWifiPlace(ssid)
            }
        }
        wifiRow.addView(addInputBtn, rowLp(0))
        wifiRow.addView(currentWifiBtn, rowLp(8))
        placeCard.addView(wifiRow, matchWrap(topDp = 8))

        val geoRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        radiusInput = EditText(this).apply {
            hint = "반경(m)"
            inputType = TYPE_CLASS_NUMBER
            setSingleLine(true)
            setText("150")
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setTextColor(C.INK)
            setHintTextColor(C.SUB)
            setBackground(roundBg(C.BG, 10f, C.LINE))
            setPadding(dp(10), dp(10), dp(10), dp(10))
        }
        geoRow.addView(
            radiusInput,
            LinearLayout.LayoutParams(dp(110), LinearLayout.LayoutParams.WRAP_CONTENT)
        )
        val addLocBtn = smallButton("현재 위치 저장")
        addLocBtn.setOnClickListener { captureCurrentLocation() }
        geoRow.addView(addLocBtn, rowLp(8))
        placeCard.addView(geoRow, matchWrap(topDp = 8))

        placeStatus = textView("", 13f, false, C.SUB)
        placeCard.addView(placeStatus, matchWrap(topDp = 8))
        placesBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        placeCard.addView(placesBox, matchWrap(topDp = 4))

        // 3. Today's forced homework
        val hwCard = addSection(root, "3. 오늘의 강제 숙제")
        homeworkSwitch = Switch(this).apply {
            text = "오늘의 강제 숙제 완료"
            textSize = 16f
            setTextColor(C.INK)
        }
        homeworkSwitch.setOnClickListener {
            if (Prefs.isAutoSync(this)) {
                homeworkSwitch.isChecked = Prefs.isHomeworkDone(this)
                return@setOnClickListener
            }
            Prefs.setHomeworkDone(this, homeworkSwitch.isChecked)
            refreshStatus()
            toast(
                if (homeworkSwitch.isChecked) "오늘 강제 숙제 완료 — 잠금이 해제됩니다."
                else "오늘 강제 숙제 미완료 — 장소 안이면 다시 잠깁니다."
            )
        }
        hwCard.addView(homeworkSwitch)
        homeworkNote = textView("", 13f, false, C.SUB, 1.4f)
        hwCard.addView(homeworkNote, matchWrap(topDp = 4))

        // 4. Emergency unlock
        val emCard = addSection(root, "4. 긴급 15분 해제")
        emCard.addView(
            textView(
                "잠금 중 급하게 차단 앱을 써야 할 때만 사용하세요. 하루 최대 2회, 1회 15분. " +
                    "해제하려면 서약문을 복사·붙여넣기 없이 한 글자도 틀리지 않고 타이핑해야 합니다.",
                13f, false, C.SUB
            )
        )
        pledgeBtn = button("긴급 해제 서약문 쓰기", filled = true)
        pledgeBtn.setOnClickListener {
            startActivity(Intent(this, PledgeActivity::class.java))
        }
        emCard.addView(pledgeBtn, matchWrap(topDp = 10))

        // 5. Whitelist
        val appCard = addSection(root, "5. 허용 앱 (화이트리스트)")
        appCard.addView(
            textView(
                "기본 허용: 하루 통제실·전화·문자·설정·계산기·사전. 아래 체크박스로 편집할 수 있습니다. " +
                    "(시스템 UI·키보드·권한 창은 자동 허용)",
                13f, false, C.SUB
            )
        )
        appListBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        appCard.addView(appListBox, matchWrap(topDp = 8))
        buildAppList()
    }

    // ---------- Remote dashboard ----------
    /** Trims and validates the URL field. Returns "" for bundled-only, or null if invalid. */
    private fun validatedRemoteUrl(raw: String): String? {
        val v = raw.trim()
        if (v.isEmpty()) return ""
        val u = Uri.parse(v)
        if (u.scheme?.equals("https", ignoreCase = true) != true || u.host.isNullOrBlank()) {
            toast("https:// 로 시작하는 올바른 주소를 입력해 주세요. (비우면 내장 페이지만 사용)")
            return null
        }
        return v
    }

    private fun saveRemoteUrl(reload: Boolean) {
        val v = validatedRemoteUrl(remoteUrlInput.text?.toString() ?: "") ?: return
        Prefs.setRemoteUrl(this, v)
        remoteUrlInput.setText(v)
        if (reload) {
            Prefs.requestReload(this)
            toast("최신 페이지를 다시 불러옵니다…")
            finish()
        } else {
            toast(
                if (v.isEmpty()) "저장했습니다. 내장 페이지만 사용합니다."
                else "저장했습니다. 하루 통제실로 돌아가면 새 주소로 불러옵니다."
            )
            refreshStatus()
        }
    }

    private fun restoreDefaultRemoteUrl() {
        Prefs.resetRemoteUrl(this)
        remoteUrlInput.setText(Prefs.DEFAULT_REMOTE_URL)
        toast("기본 주소로 복원했습니다.")
        refreshStatus()
    }

    // ---------- Section helper ----------
    private fun addSection(root: LinearLayout, title: String): LinearLayout {
        val t = textView(title, 16f, true, C.INK)
        root.addView(t, matchWrap(topDp = 20, bottomDp = 8))
        val c = card()
        root.addView(c, matchWrap(0))
        return c
    }

    private fun rowLp(leftDp: Int): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            leftMargin = dp(leftDp)
        }

    private fun lpWrapper(): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )

    private fun toast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    // ---------- Lifecycle ----------
    override fun onResume() {
        super.onResume()
        refreshPermissions()
        refreshPlaces()
        refreshStatus()
        handler.removeCallbacks(ticker)
        handler.post(ticker)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(ticker)
    }

    // ---------- Permissions ----------
    private fun refreshPermissions() {
        permBox.removeAllViews()
        addPermRow(
            "① 사용 정보 접근 (앱 사용 기록)",
            "차단 보조(UsageStatsManager)에 사용",
            Permissions.hasUsageAccess(this)
        ) {
            try {
                startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            } catch (e: Exception) {
                openAppSettings()
            }
        }
        addPermRow(
            "② 접근성 서비스",
            "잠금 중 차단 앱이 열리면 즉시 막는 핵심 권한",
            Permissions.hasAccessibility(this)
        ) {
            try {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            } catch (e: Exception) {
                openAppSettings()
            }
        }
        addPermRow(
            "③ 다른 앱 위에 표시",
            "잠금 화면(BlockActivity)을 띄우는 데 필요",
            Permissions.hasOverlay(this)
        ) {
            try {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                )
            } catch (e: Exception) {
                openAppSettings()
            }
        }
        addPermRow(
            "④ 위치",
            "Wi-Fi 이름 읽기·장소 반경 판정 (Android 14는 '항상 허용' 권장)",
            Permissions.hasLocation(this)
        ) {
            onLocationRowClick()
        }
        if (Build.VERSION.SDK_INT >= 33) {
            addPermRow(
                "＋ 알림",
                "Placelock 상태 알림 표시 (권장)",
                Permissions.hasNotifications(this)
            ) {
                permLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
            }
        }
    }

    private fun addPermRow(title: String, desc: String, ok: Boolean, onClick: () -> Unit) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, dp(8))
        }
        val badge = textView(if (ok) "허용" else "필요", 12f, true, if (ok) C.OK else C.BAD)
        badge.gravity = Gravity.CENTER
        badge.setPadding(dp(8), dp(4), dp(8), dp(4))
        badge.background = roundBg(if (ok) C.OK_SOFT else C.BAD_SOFT, 8f)
        row.addView(
            badge,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { rightMargin = dp(10) }
        )
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(textView(title, 15f, true))
        col.addView(textView(desc, 12f, false, C.SUB))
        row.addView(col, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        val btn = smallButton(if (ok) "열기" else "설정")
        btn.setOnClickListener { onClick() }
        row.addView(
            btn,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { leftMargin = dp(6) }
        )
        permBox.addView(row)
    }

    private fun onLocationRowClick() {
        if (!Permissions.hasLocation(this)) {
            if (Build.VERSION.SDK_INT >= 33) {
                permLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                        Manifest.permission.POST_NOTIFICATIONS
                    )
                )
            } else {
                permLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            }
            toast("위치 권한을 허용해 주세요.")
        } else if (Build.VERSION.SDK_INT >= 29 && !Permissions.hasBackgroundLocation(this)) {
            toast("'위치 권한' → '항상 허용'을 선택하면 재부팅 후에도 자동 감시가 유지됩니다.")
            openAppSettings()
        } else {
            toast("위치 권한이 이미 허용되어 있습니다.")
        }
    }

    private fun openAppSettings() {
        try {
            startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:$packageName")
                )
            )
        } catch (e: Exception) {
        }
    }

    // ---------- Places ----------
    private fun refreshPlaces() {
        placesBox.removeAllViews()
        val places = Prefs.getPlaces(this)
        if (places.isEmpty()) {
            placesBox.addView(textView("등록된 장소가 없습니다.", 14f, false, C.SUB))
            return
        }
        for (p in places) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(6), 0, dp(6))
            }
            row.addView(
                textView(p.describe(), 14f, false, C.INK),
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            )
            val del = smallButton("삭제")
            del.setOnClickListener {
                val id = p.id
                Prefs.savePlaces(this, Prefs.getPlaces(this).filter { it.id != id })
                refreshPlaces()
                refreshStatus()
                syncMonitor()
            }
            row.addView(
                del,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            )
            placesBox.addView(row)
        }
    }

    private fun addWifiPlace(raw: String) {
        val ssid = raw.trim().trim('"')
        if (ssid.isEmpty()) {
            toast("Wi-Fi 이름(SSID)을 입력하거나 '현재 Wi-Fi로 추가'를 누르세요.")
            return
        }
        val places = Prefs.getPlaces(this)
        if (places.any { it.type == "wifi" && it.ssid.equals(ssid, ignoreCase = true) }) {
            toast("이미 등록된 Wi-Fi입니다.")
            return
        }
        Prefs.savePlaces(
            this,
            places + Place(id = System.currentTimeMillis().toString(36), type = "wifi", ssid = ssid)
        )
        refreshPlaces()
        refreshStatus()
        syncMonitor()
        toast("Wi-Fi \"$ssid\" 장소를 추가했습니다.")
    }

    private fun captureCurrentLocation() {
        if (!Permissions.hasLocation(this)) {
            onLocationRowClick()
            return
        }
        val radius = (radiusInput.text?.toString()?.trim()?.toFloatOrNull() ?: 150f)
            .coerceIn(20f, 5000f)
        toast("현재 위치 확인 중…")
        PlaceDetector.requestFreshLocation(this, 6000) { loc ->
            runOnUiThread {
                if (loc == null) {
                    toast("위치를 가져오지 못했습니다. 위치 서비스(GPS)를 켜고 다시 시도해 주세요.")
                } else {
                    val p = Place(
                        id = System.currentTimeMillis().toString(36),
                        type = "geo",
                        lat = loc.latitude,
                        lng = loc.longitude,
                        radius = radius
                    )
                    Prefs.savePlaces(this, Prefs.getPlaces(this) + p)
                    refreshPlaces()
                    refreshStatus()
                    syncMonitor()
                    toast("현재 위치를 반경 ${radius.toInt()}m 장소로 저장했습니다.")
                }
            }
        }
    }

    // ---------- Whitelist ----------
    private fun buildAppList() {
        appListBox.removeAllViews()
        val items = loadLaunchableApps()
        if (items.isEmpty()) {
            appListBox.addView(textView("설치된 앱 목록을 불러오지 못했습니다.", 14f, false, C.SUB))
            return
        }
        val wl = Prefs.getWhitelist(this)
        for ((label, pkg) in items) {
            val cb = CheckBox(this)
            cb.text = label
            cb.textSize = 15f
            cb.setTextColor(C.INK)
            cb.isChecked = wl.contains(pkg)
            cb.setOnCheckedChangeListener { _, checked ->
                Prefs.setWhitelisted(this, pkg, checked)
            }
            appListBox.addView(cb)
        }
    }

    @Suppress("DEPRECATION")
    private fun loadLaunchableApps(): List<Pair<String, String>> {
        val out = ArrayList<Pair<String, String>>()
        val seen = HashSet<String>()
        try {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val ris = packageManager.queryIntentActivities(intent, 0)
            for (ri in ris) {
                val pkg = ri.activityInfo?.packageName ?: continue
                if (pkg == packageName) continue
                if (!seen.add(pkg)) continue
                val label = try {
                    ri.loadLabel(packageManager).toString()
                } catch (e: Exception) {
                    pkg
                }
                out.add(label to pkg)
            }
        } catch (e: Exception) {
        }
        out.sortBy { it.first.lowercase() }
        return out
    }

    // ---------- Status ----------
    private fun refreshStatus() {
        val locked = LockState.isLocked(this)
        val places = Prefs.getPlaces(this)
        val enabled = Prefs.isPlacelockEnabled(this)

        val sb = StringBuilder()
        sb.append(if (locked) "🔴 지금 잠금 중" else "🟢 지금 잠금 아님").append("\n")
        sb.append("Placelock ").append(if (enabled) "켜짐" else "꺼짐")
        sb.append(" · 등록 장소 ").append(places.size).append("곳")
        sb.append(" · 장소 안: ").append(if (Prefs.isInPlace(this)) "예" else "아니오")
        sb.append("\n오늘 강제 숙제: ").append(if (Prefs.isHomeworkDone(this)) "완료" else "미완료")
        if (Prefs.isAutoSync(this) && Prefs.hasHomeworkInfo(this)) {
            sb.append(" (남은 ").append(Prefs.getHomeworkLeft(this)).append("건")
            val od = Prefs.getHomeworkOverdue(this)
            if (od > 0) sb.append(", 밀린 ").append(od).append("건")
            sb.append(")")
        }
        sb.append("\n현재 Wi-Fi: ").append(PlaceDetector.currentSsid(this) ?: "읽을 수 없음")
        statusText.text = sb.toString()

        val used = Prefs.emergencyUsedToday(this)
        val remaining = maxOf(0, LockState.MAX_EMERGENCY_PER_DAY - used)
        val until = Prefs.emergencyUntil(this)
        val now = System.currentTimeMillis()
        val active = until > now
        val esb = StringBuilder()
        esb.append("오늘 남은 긴급 해제: ").append(remaining).append(" / ")
            .append(LockState.MAX_EMERGENCY_PER_DAY).append("회")
        if (active) {
            val sec = ((until - now) / 1000).toInt()
            esb.append("\n지금 긴급 해제 중 — 남은 시간 ")
                .append(sec / 60).append("분 ").append(String.format("%02d", sec % 60)).append("초")
        }
        emergencyText.text = esb.toString()

        pledgeBtn.isEnabled = locked && remaining > 0 && !active
        pledgeBtn.text = when {
            active -> "긴급 해제 사용 중"
            remaining <= 0 -> "오늘 긴급 해제 2회 모두 사용"
            !locked -> "잠금 중일 때만 사용할 수 있습니다"
            else -> "긴급 해제 서약문 쓰기 (오늘 " + remaining + "회 남음)"
        }

        val auto = Prefs.isAutoSync(this)
        homeworkSwitch.isEnabled = !auto
        homeworkSwitch.isChecked = Prefs.isHomeworkDone(this)
        homeworkNote.text = if (auto) {
            "🔗 하루 통제실의 '🔒 오늘의 강제 숙제'와 자동 동기화 중입니다. 페이지에서 오늘의 강제 숙제" +
                "(밀린 숙제 포함)를 모두 완료하면 잠금이 자동으로 풀립니다." +
                if (Prefs.hasHomeworkInfo(this)) {
                    " 지금 남은 숙제 " + Prefs.getHomeworkLeft(this) + "건 · 밀린 숙제 " +
                        Prefs.getHomeworkOverdue(this) + "건."
                } else ""
        } else {
            "하루 통제실 페이지와 자동 동기화되지 않아 수동 모드입니다. 완료로 표시하면 잠금이 즉시 풀립니다. " +
                "(매일 새벽 4시에 새 날짜로 초기화)"
        }

        val savedRemote = Prefs.getRemoteUrl(this)
        remoteNote.text = when {
            savedRemote.isBlank() ->
                "현재 설정: 내장 페이지만 사용 (file:///android_asset/index.html)"
            savedRemote == Prefs.DEFAULT_REMOTE_URL ->
                "현재 설정: 기본 원격 주소 — 앱을 열 때마다 캐시를 우회해 최신판을 불러옵니다."
            savedRemote.startsWith("https://", ignoreCase = true) ->
                "현재 설정: 사용자 지정 원격 주소" +
                    if (Uri.parse(savedRemote).host?.equals("enoch4040-hub.github.io", ignoreCase = true) == true)
                        " (잠금 자동 동기화 연결됨)"
                    else " (잠금 자동 동기화 브리지는 연결되지 않음)"
            else -> "현재 설정: 잘못된 주소라 내장 페이지를 사용합니다."
        }

        placelockSwitch.isChecked = enabled
        placeStatus.text = when {
            !enabled -> "Placelock이 꺼져 있습니다."
            places.isEmpty() -> "장소를 1곳 이상 등록하세요."
            else -> "현재 " + (if (Prefs.isInPlace(this)) "장소 안 ✓" else "장소 밖") +
                " · " + if (locked) "잠금 중" else "잠금 아님"
        }
    }

    private fun syncMonitor() {
        if (Prefs.isPlacelockEnabled(this) && Prefs.getPlaces(this).isNotEmpty()) {
            LockMonitorService.start(this)
        } else {
            Prefs.setInPlace(this, false)
            LockMonitorService.stop(this)
        }
    }
}
