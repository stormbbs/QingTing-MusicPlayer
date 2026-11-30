package com.tom.musicplayer.player

import java.util.Locale

/**
 * 变速播放的档位表。
 *
 * 听英文资料时最常用的是 0.75x / 0.5x 这类慢速，但复习听过的段落也常要加速，
 * 所以一次给全 0.5 / 0.75 / 1.0 / 1.25 / 1.5 五档。
 *
 * 速度是「全局偏好」而不是按歌曲保存：一份资料里往往要来回切档，
 * 切到下一首时通常还希望保持刚才的速度。落到 SharedPreferences，服务被系统
 * 回收后重新 attach 播放器时会读回来再设一次。
 *
 * ExoPlayer 的 setPlaybackSpeed 只改时间拉伸、不改 pitch，所以慢放不会变调。
 */
object PlaybackSpeed {

    const val DEFAULT = 1.0f

    val OPTIONS: List<Float> = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f)

    private const val MIN = 0.25f
    private const val MAX = 2.0f

    /** 挡住磁盘里被改坏的值；NaN 落在区间比较里也会返回 false，一并退回默认。 */
    fun normalize(value: Float): Float = if (value in MIN..MAX) value else DEFAULT

    fun label(value: Float): String = when (value) {
        0.5f -> "0.5x"
        0.75f -> "0.75x"
        1.0f -> "1.0x"
        1.25f -> "1.25x"
        1.5f -> "1.5x"
        else -> String.format(Locale.getDefault(), "%.2fx", value)
    }

    /** 下拉菜单里跟在档位后面的一个字提示。 */
    fun hint(value: Float): String = when {
        value < 1.0f -> "慢速"
        value > 1.0f -> "快速"
        else -> "正常"
    }

    /** 通知栏按钮点一下切下一档，最后一档之后回到最慢。 */
    fun next(value: Float): Float {
        val index = OPTIONS.indexOfFirst { kotlin.math.abs(it - value) < 0.001f }
        return if (index < 0) OPTIONS.first() else OPTIONS[(index + 1) % OPTIONS.size]
    }
}
