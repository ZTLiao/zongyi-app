package com.zongyi.box.ui

import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import com.shuyu.gsyvideoplayer.video.StandardGSYVideoPlayer
import com.shuyu.gsyvideoplayer.video.base.GSYVideoView
import com.zongyi.box.R

/**
 * B 站风格控制栏的 GSY 播放器。
 *
 * 通过重写 [getLayoutId] 注入自定义控制布局（view_player_custom）：
 * 控制项放在 GSY 的 layout_top / layout_bottom 容器内，
 * 自动继承"点击切换显隐 + 播放中自动隐藏"行为（与 B 站一致），
 * 不再需要外部常驻顶栏。
 *
 * 另实现 B 站风格长按倍速：按住播放区加速（默认 [boostSpeed]），松手恢复原速。
 * 基于 GSY 基类的长按钩子 [touchLongPress]（由其内部 GestureDetector 触发，
 * 与滑动快进/亮度/音量、双击暂停、单击切控制栏天然互不冲突）。
 * 加速状态通过 [onBoostStateChange] 通知宿主，由宿主切换实际倍速并更新 UI。
 */
class BiliGSYPlayer : StandardGSYVideoPlayer {

    constructor(context: Context) : super(context)

    constructor(context: Context, attrs: AttributeSet?) : super(context, attrs)

    override fun getLayoutId(): Int = R.layout.view_player_custom

    /** 长按加速倍数 */
    var boostSpeed = 3.0f

    /** 进入/退出长按加速回调：true=开始加速，false=松手恢复 */
    var onBoostStateChange: ((Boolean) -> Unit)? = null

    private var boostMode = false

    /** GSY 的长按钩子（基类为空实现） */
    override fun touchLongPress(e: MotionEvent?) {
        if (boostMode) return
        // 仅播放中生效：暂停时长按无效，单击恢复播放的行为不变
        if (currentState != GSYVideoView.CURRENT_STATE_PLAYING) return
        // 已在滑动调进度/音量/亮度时不触发（滑动本身也会取消长按，这里双保险）
        if (mChangePosition || mChangeVolume || mBrightness) return
        boostMode = true
        onBoostStateChange?.invoke(true)
    }

    override fun onTouch(v: View, event: MotionEvent): Boolean {
        when (event.actionMasked) {
            // 兜底：上次长按没收到松手事件（如切集/切后台），复位加速状态
            MotionEvent.ACTION_DOWN -> if (boostMode) exitBoost()
            // 加速中吞掉移动事件，避免与快进/音量/亮度手势冲突
            MotionEvent.ACTION_MOVE -> if (boostMode) return true
            // 松手恢复原速；UP 照常交给 GSY 清理内部状态，
            // 长按已被 GestureDetector 消费，不会误触发"单击切换控制栏"
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> if (boostMode) exitBoost()
        }
        return super.onTouch(v, event)
    }

    private fun exitBoost() {
        boostMode = false
        onBoostStateChange?.invoke(false)
    }
}
