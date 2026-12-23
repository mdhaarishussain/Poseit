package com.poseit.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import com.poseit.app.R

/** Material Symbols, Rounded (Apache-2.0). tools/icons/symbols.py adds more; "Fill" marks the selected state. */
object PoseitIcons {
    val AccessibilityNew = R.drawable.sym_accessibility_new
    val AccessibilityNewFill = R.drawable.sym_accessibility_new_fill
    val Add = R.drawable.sym_add
    val AddPhotoAlternate = R.drawable.sym_add_photo_alternate
    val ArrowBack = R.drawable.sym_arrow_back
    val ArrowDownward = R.drawable.sym_arrow_downward
    val ArrowUpward = R.drawable.sym_arrow_upward
    val AspectRatio = R.drawable.sym_aspect_ratio
    val BrokenImage = R.drawable.sym_broken_image
    val BurstMode = R.drawable.sym_burst_mode
    val Cameraswitch = R.drawable.sym_cameraswitch
    val CenterFocusStrong = R.drawable.sym_center_focus_strong
    val Check = R.drawable.sym_check
    val CheckCircle = R.drawable.sym_check_circle
    val CheckCircleFill = R.drawable.sym_check_circle_fill
    val ChevronRight = R.drawable.sym_chevron_right
    val Circle = R.drawable.sym_circle
    val Close = R.drawable.sym_close
    val Counter3 = R.drawable.sym_counter_3
    val Delete = R.drawable.sym_delete
    val DirectionsWalk = R.drawable.sym_directions_walk
    val Draw = R.drawable.sym_draw
    val Edit = R.drawable.sym_edit
    val Error = R.drawable.sym_error
    val Favorite = R.drawable.sym_favorite
    val FavoriteFill = R.drawable.sym_favorite_fill
    val FlashAuto = R.drawable.sym_flash_auto
    val FlashOff = R.drawable.sym_flash_off
    val FlashOnFill = R.drawable.sym_flash_on_fill
    val Flip = R.drawable.sym_flip
    val FramePerson = R.drawable.sym_frame_person
    val FrontHand = R.drawable.sym_front_hand
    val GridOn = R.drawable.sym_grid_on
    val GridView = R.drawable.sym_grid_view
    val Group = R.drawable.sym_group
    val Hearing = R.drawable.sym_hearing
    val Height = R.drawable.sym_height
    val Info = R.drawable.sym_info
    val KeyboardArrowDown = R.drawable.sym_keyboard_arrow_down
    val KeyboardArrowUp = R.drawable.sym_keyboard_arrow_up
    val LightMode = R.drawable.sym_light_mode
    val Lightbulb = R.drawable.sym_lightbulb
    val Mobile = R.drawable.sym_mobile
    val MobileLandscape = R.drawable.sym_mobile_landscape
    val MoreVert = R.drawable.sym_more_vert
    val MotionPhotosAuto = R.drawable.sym_motion_photos_auto
    val NoPhotography = R.drawable.sym_no_photography
    val OpenInNew = R.drawable.sym_open_in_new
    val OpenWith = R.drawable.sym_open_with
    val PersonAdd = R.drawable.sym_person_add
    val PersonRemove = R.drawable.sym_person_remove
    val PhotoCamera = R.drawable.sym_photo_camera
    val PhotoCameraFill = R.drawable.sym_photo_camera_fill
    val PhotoLibrary = R.drawable.sym_photo_library
    val PhotoLibraryFill = R.drawable.sym_photo_library_fill
    val Redo = R.drawable.sym_redo
    val RestartAlt = R.drawable.sym_restart_alt
    val Search = R.drawable.sym_search
    val Settings = R.drawable.sym_settings
    val Share = R.drawable.sym_share
    val StopFill = R.drawable.sym_stop_fill
    val SwapHoriz = R.drawable.sym_swap_horiz
    val Timer = R.drawable.sym_timer
    val Tune = R.drawable.sym_tune
    val Undo = R.drawable.sym_undo
    val Visibility = R.drawable.sym_visibility
    val VisibilityOff = R.drawable.sym_visibility_off
    val VolumeUp = R.drawable.sym_volume_up
    val Wallpaper = R.drawable.sym_wallpaper
    val ZoomOutMap = R.drawable.sym_zoom_out_map
}

/** One of [PoseitIcons]. Give a [label] unless the text beside it already says the same. */
@Composable
fun Sym(@DrawableRes icon: Int, label: String?, modifier: Modifier = Modifier, tint: Color = LocalContentColor.current) =
    Icon(painterResource(icon), contentDescription = label, modifier = modifier, tint = tint)
