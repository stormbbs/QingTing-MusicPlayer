package com.tom.musicplayer.model

/**
 * 当前这首歌的 A/B 复听状态。
 *
 * A、B 都是「相对这首歌开头」的毫秒位置；两点齐了并且顺序正确才算 [ready]。
 * 状态由 PlayerController 统一持有：播放页只负责显示和发指令，
 * 循环判定放在控制器里，锁屏 / 息屏 / 通知栏控制时也不会断。
 */
data class AbRepeatState(
    val songKey: String? = null,
    val aMs: Long? = null,
    val bMs: Long? = null,
    val enabled: Boolean = false
) {
    val ready: Boolean get() = aMs != null && bMs != null && bMs > aMs

    /** 区间长度，两点没齐时为 0。 */
    val spanMs: Long get() = if (ready) bMs!! - aMs!! else 0L
}
