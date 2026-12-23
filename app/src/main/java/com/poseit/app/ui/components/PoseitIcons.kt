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
    val AddAPhoto = R.drawable.sym_add_a_photo
    val AddPhotoAlternate = R.drawable.sym_add_photo_alternate
    val ArrowBack = R.drawable.sym_arrow_back
    val ArrowDownward = R.drawable.sym_arrow_downward
    val ArrowForward = R.drawable.sym_arrow_forward
    val ArrowUpward = R.drawable.sym_arrow_upward
    val AspectRatio = R.drawable.sym_aspect_ratio
    val BackHand = R.drawable.sym_back_hand
    val Bookmark = R.drawable.sym_bookmark
    val BookmarkFill = R.drawable.sym_bookmark_fill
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
    val ContentCopy = R.drawable.sym_content_copy
    val Contrast = R.drawable.sym_contrast
    val CropFree = R.drawable.sym_crop_free
    val DarkMode = R.drawable.sym_dark_mode
    val Delete = R.drawable.sym_delete
    val Description = R.drawable.sym_description
    val DirectionsWalk = R.drawable.sym_directions_walk
    val Download = R.drawable.sym_download
    val DragPan = R.drawable.sym_drag_pan
    val Draw = R.drawable.sym_draw
    val Edit = R.drawable.sym_edit
    val EmojiPeople = R.drawable.sym_emoji_people
    val Error = R.drawable.sym_error
    val Exposure = R.drawable.sym_exposure
    val Favorite = R.drawable.sym_favorite
    val FavoriteFill = R.drawable.sym_favorite_fill
    val FilterCenterFocus = R.drawable.sym_filter_center_focus
    val FilterList = R.drawable.sym_filter_list
    val FlashAuto = R.drawable.sym_flash_auto
    val FlashOff = R.drawable.sym_flash_off
    val FlashOn = R.drawable.sym_flash_on
    val FlashOnFill = R.drawable.sym_flash_on_fill
    val Flip = R.drawable.sym_flip
    val FramePerson = R.drawable.sym_frame_person
    val FrontHand = R.drawable.sym_front_hand
    val FrontHandFill = R.drawable.sym_front_hand_fill
    val Gavel = R.drawable.sym_gavel
    val GridOff = R.drawable.sym_grid_off
    val GridOn = R.drawable.sym_grid_on
    val GridView = R.drawable.sym_grid_view
    val Group = R.drawable.sym_group
    val Groups = R.drawable.sym_groups
    val Hearing = R.drawable.sym_hearing
    val Height = R.drawable.sym_height
    val Help = R.drawable.sym_help
    val History = R.drawable.sym_history
    val Image = R.drawable.sym_image
    val Info = R.drawable.sym_info
    val KeyboardArrowDown = R.drawable.sym_keyboard_arrow_down
    val KeyboardArrowUp = R.drawable.sym_keyboard_arrow_up
    val Layers = R.drawable.sym_layers
    val License = R.drawable.sym_license
    val LightMode = R.drawable.sym_light_mode
    val Lightbulb = R.drawable.sym_lightbulb
    val LightbulbFill = R.drawable.sym_lightbulb_fill
    val Lock = R.drawable.sym_lock
    val LockFill = R.drawable.sym_lock_fill
    val LockOpen = R.drawable.sym_lock_open
    val Mobile = R.drawable.sym_mobile
    val MobileLandscape = R.drawable.sym_mobile_landscape
    val MoreVert = R.drawable.sym_more_vert
    val Mobile = R.drawable.sym_mobile
    val MotionPhotosAuto = R.drawable.sym_motion_photos_auto
    val NoPhotography = R.drawable.sym_no_photography
    val OpenInNew = R.drawable.sym_open_in_new
    val OpenWith = R.drawable.sym_open_with
    val Palette = R.drawable.sym_palette
    val Person = R.drawable.sym_person
    val PersonAdd = R.drawable.sym_person_add
    val PersonFill = R.drawable.sym_person_fill
    val PersonRemove = R.drawable.sym_person_remove
    val PhotoCamera = R.drawable.sym_photo_camera
    val PhotoCameraBack = R.drawable.sym_photo_camera_back
    val PhotoCameraFill = R.drawable.sym_photo_camera_fill
    val PhotoCameraFront = R.drawable.sym_photo_camera_front
    val PhotoLibrary = R.drawable.sym_photo_library
    val PhotoLibraryFill = R.drawable.sym_photo_library_fill
    val PhotoSizeSelectLarge = R.drawable.sym_photo_size_select_large
    val Pinch = R.drawable.sym_pinch
    val PlayArrow = R.drawable.sym_play_arrow
    val PlayArrowFill = R.drawable.sym_play_arrow_fill
    val RecordVoiceOver = R.drawable.sym_record_voice_over
    val Redo = R.drawable.sym_redo
    val Refresh = R.drawable.sym_refresh
    val Replay = R.drawable.sym_replay
    val RestartAlt = R.drawable.sym_restart_alt
    val RotateRight = R.drawable.sym_rotate_right
    val Save = R.drawable.sym_save
    val Search = R.drawable.sym_search
    val Settings = R.drawable.sym_settings
    val Share = R.drawable.sym_share
    val Shuffle = R.drawable.sym_shuffle
    val SkipNext = R.drawable.sym_skip_next
    val SkipPrevious = R.drawable.sym_skip_previous
    val Sort = R.drawable.sym_sort
    val StarFill = R.drawable.sym_star_fill
    val Stop = R.drawable.sym_stop
    val StopFill = R.drawable.sym_stop_fill
    val Straighten = R.drawable.sym_straighten
    val SwapHoriz = R.drawable.sym_swap_horiz
    val Timer = R.drawable.sym_timer
    val TimerOff = R.drawable.sym_timer_off
    val TouchApp = R.drawable.sym_touch_app
    val Tune = R.drawable.sym_tune
    val Undo = R.drawable.sym_undo
    val Upload = R.drawable.sym_upload
    val Videocam = R.drawable.sym_videocam
    val Visibility = R.drawable.sym_visibility
    val VisibilityFill = R.drawable.sym_visibility_fill
    val VisibilityOff = R.drawable.sym_visibility_off
    val VolumeOff = R.drawable.sym_volume_off
    val VolumeUp = R.drawable.sym_volume_up
    val VolumeUpFill = R.drawable.sym_volume_up_fill
    val Wallpaper = R.drawable.sym_wallpaper
    val Warning = R.drawable.sym_warning
    val ZoomOutMap = R.drawable.sym_zoom_out_map
}

/** One of [PoseitIcons]. Give a [label] unless the text beside it already says the same. */
@Composable
fun Sym(@DrawableRes icon: Int, label: String?, modifier: Modifier = Modifier, tint: Color = LocalContentColor.current) =
    Icon(painterResource(icon), contentDescription = label, modifier = modifier, tint = tint)
