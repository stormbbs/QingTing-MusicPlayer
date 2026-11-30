package com.tom.musicplayer.player

import android.os.Bundle
import androidx.media3.session.SessionCommand

/**
 * 界面与通知栏之间约定的「自定义命令」。
 *
 * Media3 的 MediaSession 允许 App 自己定义动作按钮（custom layout），
 * 通知栏、锁屏甚至车机都会把它当成一组额外按钮显示出来 ——
 * 「收藏当前这首歌」「下载当前这首歌」就走这条路，不用进 App 也能直接点。
 */
object MediaCommands {

    const val TOGGLE_FAVORITE = "com.tom.musicplayer.TOGGLE_FAVORITE"

    /** 下载正在播放的那一首（只在播在线歌时下发）。 */
    const val DOWNLOAD_CURRENT = "com.tom.musicplayer.DOWNLOAD_CURRENT"

    /** 通知栏开关 A–B 循环；标好 A/B 两点后才会下发这个按钮。 */
    const val TOGGLE_AB_REPEAT = "com.tom.musicplayer.TOGGLE_AB_REPEAT"

    /** 通知栏点一下切到下一档倍速（0.5 → 0.75 → 1.0 → 1.25 → 1.5 → 回到 0.5）。 */
    const val CYCLE_SPEED = "com.tom.musicplayer.CYCLE_SPEED"

    fun toggleFavorite(): SessionCommand = SessionCommand(TOGGLE_FAVORITE, Bundle.EMPTY)

    fun downloadCurrent(): SessionCommand = SessionCommand(DOWNLOAD_CURRENT, Bundle.EMPTY)

    fun toggleAbRepeat(): SessionCommand = SessionCommand(TOGGLE_AB_REPEAT, Bundle.EMPTY)

    fun cycleSpeed(): SessionCommand = SessionCommand(CYCLE_SPEED, Bundle.EMPTY)
}
