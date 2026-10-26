package com.lagradost.cloudstream4.desktop.ui

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lagradost.cloudstream4.desktop.res.Res
import com.lagradost.cloudstream4.desktop.res.*
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

/** The Android app's own vector icons, so the desktop app looks the same. */
object AppIcons {
    val Home = Res.drawable.home_icon_outline_24
    val HomeFilled = Res.drawable.home_icon_filled_24
    val Search = Res.drawable.search_icon
    val Library = Res.drawable.library_icon
    val LibraryFilled = Res.drawable.library_icon_filled
    val Download = Res.drawable.netflix_download
    val Settings = Res.drawable.ic_outline_settings_24
    val Play = Res.drawable.ic_baseline_play_arrow_24
    val Bookmark = Res.drawable.ic_baseline_bookmark_24
    val BookmarkOutline = Res.drawable.ic_baseline_bookmark_border_24
    val Favorite = Res.drawable.ic_baseline_favorite_24
    val FavoriteOutline = Res.drawable.ic_baseline_favorite_border_24
    val Share = Res.drawable.ic_outline_share_24
    val More = Res.drawable.ic_baseline_more_vert_24
    val Star = Res.drawable.ic_baseline_star_24
    val Back = Res.drawable.ic_baseline_arrow_back_24
    val Close = Res.drawable.ic_baseline_close_24
    val Info = Res.drawable.ic_outline_info_24
    val Subtitles = Res.drawable.ic_baseline_subtitles_24
    val Sort = Res.drawable.ic_baseline_sort_24
    val Filter = Res.drawable.ic_baseline_filter_list_24
    val Refresh = Res.drawable.ic_refresh
    val Check = Res.drawable.ic_baseline_check_24
    val Add = Res.drawable.ic_baseline_add_24
    val Delete = Res.drawable.delete_24px
    val Extension = Res.drawable.ic_baseline_extension_24
    val Language = Res.drawable.ic_baseline_language_24
    val Tune = Res.drawable.ic_baseline_tune_24
    val Account = Res.drawable.ic_outline_account_circle_24
    val KidStar = Res.drawable.kid_star_24px
    val Notifications = Res.drawable.ic_baseline_notifications_active_24
    val Update = Res.drawable.ic_baseline_system_update_24
    val Folder = Res.drawable.ic_baseline_folder_open_24
    val Speed = Res.drawable.ic_baseline_speed_24
    val Public = Res.drawable.ic_baseline_public_24
    val Watched = Res.drawable.ic_outline_remove_red_eye_24
    val Pause = Res.drawable.ic_baseline_pause_24
    val Downloading = Res.drawable.baseline_downloading_24
    val Edit = Res.drawable.ic_baseline_edit_24
    val Forward = Res.drawable.ic_baseline_arrow_forward_24
    val DeleteOutline = Res.drawable.ic_baseline_delete_outline_24
    val Replay = Res.drawable.ic_baseline_replay_24
}

@Composable
fun AppIcon(icon: DrawableResource, modifier: Modifier = Modifier, size: Dp = 24.dp, tint: Color = LocalContentColor.current) {
    Icon(painterResource(icon), null, modifier.size(size), tint)
}

