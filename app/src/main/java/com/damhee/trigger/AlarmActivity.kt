package com.damhee.trigger

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit

/** 알람 화면: 아이콘 + 남겨둔 내용을 아주 크게 + 끄기 + "다시 알려줘" 고르기 */
class AlarmActivity : Activity() {
    private var alarmId = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        render(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        render(intent)
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun label(s: String, sp: Float, bold: Boolean = false, alpha: Float = 1f) =
        TextView(this).apply {
            text = s
            setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
            setTextColor(Color.WHITE)
            this.alpha = alpha
            gravity = Gravity.CENTER
            if (bold) typeface = Typeface.DEFAULT_BOLD
        }

    /** "다시 알려줘" 고를 것들: (이름, 울릴 시각) */
    private fun choices(): List<Pair<String, LocalDateTime>> {
        val now = LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES)
        val today = LocalDate.now()
        val tomorrow = today.plusDays(1)
        val out = mutableListOf(
            "10분 뒤" to now.plusMinutes(10),
            "30분 뒤" to now.plusMinutes(30),
            "1시간 뒤" to now.plusHours(1),
        )
        val tonight = LocalDateTime.of(today, LocalTime.of(22, 0))
        out += if (now.plusMinutes(10).isBefore(tonight)) "오늘 저녁 10시" to tonight
        else "내일 아침 8시" to LocalDateTime.of(tomorrow, LocalTime.of(8, 0))
        out += "내일 이 시각" to now.plusDays(1)
        out += "내일 저녁 9시" to LocalDateTime.of(tomorrow, LocalTime.of(21, 0))
        return out
    }

    /** 버튼 아래 작은 글씨: 오늘이면 시각만, 아니면 날짜까지 */
    private fun small(x: LocalDateTime): String {
        val t = Fmt.listTime(x)
        val d = Fmt.listDate(x)
        return if (d == LocalDate.now()) t else "${Fmt.date(d)} $t"
    }

    private fun render(i: Intent) {
        alarmId = i.getIntExtra("id", -1)
        val a = AlarmStore.get(this, alarmId)
        if (a == null) {
            finish()
            return
        }
        val cat = Cats.of(a.cat)
        window.statusBarColor = cat.color
        window.navigationBarColor = cat.color

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(20))
            gravity = Gravity.CENTER_HORIZONTAL
        }

        root.addView(label(cat.emoji, 76f))
        root.addView(label(Fmt.sentence(a), 40f, bold = true).apply { setPadding(0, dp(8), 0, 0) })
        root.addView(label("잊지 마세요", 20f, alpha = 0.9f).apply { setPadding(0, dp(10), 0, dp(18)) })

        root.addView(
            button("🔊 다시 듣기", 0x33FFFFFF, Color.WHITE, 19f) {
                try {
                    startService(Intent(this, AlarmService::class.java).setAction(AlarmService.ACTION_SPEAK))
                } catch (_: Exception) {
                }
            },
            LinearLayout.LayoutParams(MATCH_PARENT, dp(56))
        )
        root.addView(View(this), LinearLayout.LayoutParams(MATCH_PARENT, dp(10)))
        root.addView(
            button("✓ 확인했어요 (끄기)", Color.WHITE, cat.color, 26f) {
                Actions.done(this, alarmId)
                finish()
            },
            LinearLayout.LayoutParams(MATCH_PARENT, dp(84))
        )

        root.addView(label("⏰ 다시 알려줘", 19f, bold = true).apply {
            gravity = Gravity.START
            setPadding(dp(4), dp(20), 0, dp(8))
        }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        val list = choices()
        for (r in 0 until 3) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            for (c in 0 until 2) {
                val (name, at) = list[r * 2 + c]
                val b = button("$name\n${small(at)}", 0x33FFFFFF, Color.WHITE, 18f) {
                    Actions.snoozeTo(this, alarmId, Fmt.toMs(at))
                    finish()
                }
                row.addView(b, LinearLayout.LayoutParams(0, dp(70), 1f).apply {
                    setMargins(if (c == 0) 0 else dp(5), 0, if (c == 0) dp(5) else 0, 0)
                })
            }
            root.addView(row, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = dp(10) })
        }
        root.addView(
            button("📅 다른 날·시각 고르기", 0x30000000, Color.WHITE, 19f) {
                Actions.silence(this, alarmId)
                startActivity(
                    Intent(this, MainActivity::class.java)
                        .putExtra(MainActivity.EXTRA_EDIT, alarmId)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                )
                finish()
            },
            LinearLayout.LayoutParams(MATCH_PARENT, dp(60))
        )

        val scroll = ScrollView(this).apply {
            setBackgroundColor(cat.color)
            isFillViewport = true
            addView(root, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
        setContentView(scroll)
    }

    private fun button(t: String, fill: Int, textColor: Int, sp: Float, onClick: () -> Unit) =
        TextView(this).apply {
            text = t
            setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
            setTextColor(textColor)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setLineSpacing(0f, 1.05f)
            background = GradientDrawable().apply {
                setColor(fill)
                cornerRadius = dp(16).toFloat()
            }
            isClickable = true
            setOnClickListener { onClick() }
        }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        // 뒤로가기로는 안 꺼짐 — 확인했어요나 다시 알려줘를 눌러야 함
    }
}
