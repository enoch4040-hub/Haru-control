package com.tnw.harucontrol

import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton

/**
 * Emergency 15-minute unlock: the user must type a long Korean pledge with zero typos.
 * Paste/cut/copy are blocked. Max 2 uses per day.
 */
class PledgeActivity : AppCompatActivity() {

    private lateinit var input: EditText
    private lateinit var progress: TextView
    private lateinit var submit: MaterialButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val scroll = ScrollView(this)
        scroll.setBackgroundColor(C.BG)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(36))
        }
        scroll.addView(root)
        setContentView(scroll)

        root.addView(textView("긴급 15분 해제 서약", 22f, true))

        val remaining = maxOf(0, LockState.MAX_EMERGENCY_PER_DAY - Prefs.emergencyUsedToday(this))
        val info = textView(
            "하루 최대 2회 · 1회 15분만 해제됩니다. 오늘 남은 횟수 " + remaining + "/2회.\n" +
                "아래 문장을 한 글자도 틀리지 않고 직접 타이핑해야 해제됩니다. (복사·붙여넣기 차단)",
            14f, false, C.SUB
        )
        root.addView(info, matchWrap(topDp = 8))

        val pledgeCard = card()
        val pledgeView = textView(PLEDGE, 16f, true, C.INK, 1.5f)
        pledgeView.setTextIsSelectable(false)
        pledgeCard.addView(pledgeView)
        root.addView(pledgeCard, matchWrap(topDp = 14))

        root.addView(textView("여기에 그대로 입력", 13f, true, C.SUB), matchWrap(topDp = 16))

        input = NoPasteEditText(this).apply {
            hint = "위 문장을 그대로 타이핑하세요"
            inputType = InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            imeOptions = EditorInfo.IME_FLAG_NO_EXTRACT_UI or
                EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 16f)
            setTextColor(C.INK)
            setHintTextColor(C.SUB)
            background = roundBg(C.CARD, 12f, C.LINE)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            gravity = Gravity.TOP or Gravity.START
            minLines = 4
            maxLines = 8
            isLongClickable = false
            setTextIsSelectable(false)
            isVerticalScrollBarEnabled = true
        }
        root.addView(input, matchExact(heightDp = 150, topDp = 6))

        progress = textView("일치 0 / " + PLEDGE.length + "자", 13f, false, C.SUB)
        root.addView(progress, matchWrap(topDp = 8))

        submit = button("서약 완료 · 15분 해제", filled = true)
        submit.isEnabled = false
        submit.setOnClickListener { redeem() }
        root.addView(submit, matchWrap(topDp = 14))

        val cancel = button("취소")
        cancel.setOnClickListener { finish() }
        root.addView(cancel, matchWrap(topDp = 8))

        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                checkMatch()
            }
        })

        checkMatch()
    }

    private fun typedText(): String =
        input.text?.toString()?.replace("\r", "")?.trim() ?: ""

    private fun checkMatch() {
        val typed = typedText()
        val ok = typed == PLEDGE
        var match = 0
        while (match < typed.length && match < PLEDGE.length && typed[match] == PLEDGE[match]) match++
        submit.isEnabled = ok
        if (ok) {
            progress.text = "✅ 정확히 일치합니다. 아래 서약 버튼을 누르세요."
            progress.setTextColor(C.OK)
        } else {
            progress.setTextColor(C.SUB)
            progress.text = if (match < typed.length) {
                "일치 " + match + " / " + PLEDGE.length + "자 — " + (match + 1) + "번째 글자부터 다릅니다"
            } else {
                "일치 " + match + " / " + PLEDGE.length + "자"
            }
        }
    }

    private fun redeem() {
        if (typedText() != PLEDGE) return
        if (Prefs.useEmergency(this, LockState.EMERGENCY_MINUTES)) {
            Toast.makeText(this, "15분 해제 시작. 15분 뒤 다시 잠깁니다.", Toast.LENGTH_LONG).show()
            setResult(RESULT_OK)
            finish()
        } else {
            Toast.makeText(this, "오늘 긴급 해제를 모두 썼거나 이미 해제 중입니다.", Toast.LENGTH_LONG).show()
            finish()
        }
    }

    companion object {
        const val PLEDGE =
            "나는 오늘의 강제 숙제를 끝내지 못한 채 잠금을 피하려 한다는 사실을 인정한다. " +
                "지금 받는 15분은 도망치는 시간이 아니라 책상으로 돌아오기 위한 숨 고르기일 뿐이다. " +
                "이 시간이 끝나면 반드시 하루 통제실로 돌아가 남은 숙제를 끝내고, 오늘 마감을 누르겠다. " +
                "이 약속을 어기면 다시 이 서약을 쓰고 더 오래 앉아 있겠다."
    }
}
