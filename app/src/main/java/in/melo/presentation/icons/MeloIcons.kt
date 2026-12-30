/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.icons

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import `in`.melo.ui.theme.MeloDesign
import androidx.compose.material.icons.automirrored.rounded.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import `in`.melo.R
import com.composables.sfsymbols.SfSymbols
import com.composables.sfsymbols.monochrome.SFAirplayAudio
import com.composables.sfsymbols.monochrome.SFAntennaRadiowavesLeftAndRight
import com.composables.sfsymbols.monochrome.SFAntennaRadiowavesLeftAndRightSlash
import com.composables.sfsymbols.monochrome.SFArchivebox
import com.composables.sfsymbols.monochrome.SFInfinity
import com.composables.sfsymbols.monochrome.SFArrowClockwise
import com.composables.sfsymbols.monochrome.SFArrowCounterclockwise
import com.composables.sfsymbols.monochrome.SFArrowDown
import com.composables.sfsymbols.monochrome.SFArrowDownCircle
import com.composables.sfsymbols.monochrome.SFArrowDownCircleFill
import com.composables.sfsymbols.monochrome.SFArrowBackward
import com.composables.sfsymbols.monochrome.SFArrowForward
import com.composables.sfsymbols.monochrome.SFArrowLeftArrowRight
import com.composables.sfsymbols.monochrome.SFArrowUpArrowDown
import com.composables.sfsymbols.monochrome.SFArrowUpDocument
import com.composables.sfsymbols.monochrome.SFArrowUturnBackward
import com.composables.sfsymbols.monochrome.SFBackwardEndFill
import com.composables.sfsymbols.monochrome.SFBackwardFill
import com.composables.sfsymbols.monochrome.SFBattery100percent
import com.composables.sfsymbols.monochrome.SFBubbleLeftAndBubbleRight
import com.composables.sfsymbols.monochrome.SFCableConnectorSlash
import com.composables.sfsymbols.monochrome.SFCar
import com.composables.sfsymbols.monochrome.SFCpu
import com.composables.sfsymbols.monochrome.SFCellularbars
import com.composables.sfsymbols.monochrome.SFCharacterBubble
import com.composables.sfsymbols.monochrome.SFChartLineUptrendXyaxis
import com.composables.sfsymbols.monochrome.SFChecklist
import com.composables.sfsymbols.monochrome.SFCheckmark
import com.composables.sfsymbols.monochrome.SFCheckmarkCircle
import com.composables.sfsymbols.monochrome.SFCheckmarkCircleFill
import com.composables.sfsymbols.monochrome.SFChevronBackward
import com.composables.sfsymbols.monochrome.SFChevronDown
import com.composables.sfsymbols.monochrome.SFChevronRight
import com.composables.sfsymbols.monochrome.SFChevronUp
import com.composables.sfsymbols.monochrome.SFChevronUpChevronDown
import com.composables.sfsymbols.monochrome.SFClock
import com.composables.sfsymbols.monochrome.SFClockArrowTriangleheadCounterclockwiseRotate90
import com.composables.sfsymbols.monochrome.SFDotRadiowavesLeftAndRight
import com.composables.sfsymbols.monochrome.SFDrop
import com.composables.sfsymbols.monochrome.SFEllipsis
import com.composables.sfsymbols.monochrome.SFExclamationmarkCircle
import com.composables.sfsymbols.monochrome.SFEye
import com.composables.sfsymbols.monochrome.SFEyeSlash
import com.composables.sfsymbols.monochrome.SFFolder
import com.composables.sfsymbols.monochrome.SFForwardEndFill
import com.composables.sfsymbols.monochrome.SFForwardFill
import com.composables.sfsymbols.monochrome.SFGearshape
import com.composables.sfsymbols.monochrome.SFGlobe
import com.composables.sfsymbols.monochrome.SFHandPointLeft
import com.composables.sfsymbols.monochrome.SFHandTap
import com.composables.sfsymbols.monochrome.SFHeadphones
import com.composables.sfsymbols.monochrome.SFHeart
import com.composables.sfsymbols.monochrome.SFHeartFill
import com.composables.sfsymbols.monochrome.SFHifispeaker
import com.composables.sfsymbols.monochrome.SFHouse
import com.composables.sfsymbols.monochrome.SFHouseFill
import com.composables.sfsymbols.monochrome.SFIcloudAndArrowUp
import com.composables.sfsymbols.monochrome.SFIcloudSlash
import com.composables.sfsymbols.monochrome.SFInternaldrive
import com.composables.sfsymbols.monochrome.SFIphone
import com.composables.sfsymbols.monochrome.SFIphoneRadiowavesLeftAndRight
import com.composables.sfsymbols.monochrome.SFLadybug
import com.composables.sfsymbols.monochrome.SFLine3Horizontal
import com.composables.sfsymbols.monochrome.SFLink
import com.composables.sfsymbols.monochrome.SFListBullet
import com.composables.sfsymbols.monochrome.SFListBulletRectangle
import com.composables.sfsymbols.monochrome.SFLock
import com.composables.sfsymbols.monochrome.SFMacbookAndIphone
import com.composables.sfsymbols.monochrome.SFMacwindow
import com.composables.sfsymbols.monochrome.SFPaintpalette
import com.composables.sfsymbols.monochrome.SFPhotoArtframe
import com.composables.sfsymbols.monochrome.SFSquareBottomhalfFilled
import com.composables.sfsymbols.monochrome.SFPhotoOnRectangle
import com.composables.sfsymbols.monochrome.SFTag
import com.composables.sfsymbols.monochrome.SFMagnifyingglass
import com.composables.sfsymbols.monochrome.SFGaugeWithNeedle
import com.composables.sfsymbols.monochrome.SFMicrophone
import com.composables.sfsymbols.monochrome.SFMinus
import com.composables.sfsymbols.monochrome.SFWaveformSlash
import com.composables.sfsymbols.monochrome.SFMusicMicrophone
import com.composables.sfsymbols.monochrome.SFMusicNote
import com.composables.sfsymbols.monochrome.SFMusicNoteHouse
import com.composables.sfsymbols.monochrome.SFNosign
import com.composables.sfsymbols.monochrome.SFPaintbrushPointed
import com.composables.sfsymbols.monochrome.SFPaperclip
import com.composables.sfsymbols.monochrome.SFPauseFill
import com.composables.sfsymbols.monochrome.SFPencil
import com.composables.sfsymbols.monochrome.SFPerson
import com.composables.sfsymbols.monochrome.SFPersonCropCircle
import com.composables.sfsymbols.monochrome.SFPhoto
import com.composables.sfsymbols.monochrome.SFPin
import com.composables.sfsymbols.monochrome.SFPinFill
import com.composables.sfsymbols.monochrome.SFPlayCircle
import com.composables.sfsymbols.monochrome.SFPlayFill
import com.composables.sfsymbols.monochrome.SFPlus
import com.composables.sfsymbols.monochrome.SFPower
import com.composables.sfsymbols.monochrome.SFQuoteBubble
import com.composables.sfsymbols.monochrome.SFRectangle3Group
import com.composables.sfsymbols.monochrome.SFRectangleSplit3x1
import com.composables.sfsymbols.monochrome.SFRectangleStack
import com.composables.sfsymbols.monochrome.SFRepeat
import com.composables.sfsymbols.monochrome.SFRepeat1
import com.composables.sfsymbols.monochrome.SFScope
import com.composables.sfsymbols.monochrome.SFShuffle
import com.composables.sfsymbols.monochrome.SFSliderHorizontal3
import com.composables.sfsymbols.monochrome.SFSparkles
import com.composables.sfsymbols.monochrome.SFSpeakerWave1
import com.composables.sfsymbols.monochrome.SFSpeakerWave2
import com.composables.sfsymbols.monochrome.SFSquareAndArrowDown
import com.composables.sfsymbols.monochrome.SFSquareAndArrowUp
import com.composables.sfsymbols.monochrome.SFSquareGrid2x2
import com.composables.sfsymbols.monochrome.SFSquareStack
import com.composables.sfsymbols.monochrome.SFSquareStackFill
import com.composables.sfsymbols.monochrome.SFStar
import com.composables.sfsymbols.monochrome.SFStarFill
import com.composables.sfsymbols.monochrome.SFSunMax
import com.composables.sfsymbols.monochrome.SFTablecells
import com.composables.sfsymbols.monochrome.SFTextAligncenter
import com.composables.sfsymbols.monochrome.SFTextAlignleft
import com.composables.sfsymbols.monochrome.SFTextAlignright
import com.composables.sfsymbols.monochrome.SFTextBadgePlus
import com.composables.sfsymbols.monochrome.SFTextLineFirstAndArrowtriangleForward
import com.composables.sfsymbols.monochrome.SFTextMagnifyingglass
import com.composables.sfsymbols.monochrome.SFTextformat
import com.composables.sfsymbols.monochrome.SFTimer
import com.composables.sfsymbols.monochrome.SFTrash
import com.composables.sfsymbols.monochrome.SFTv
import com.composables.sfsymbols.monochrome.SFWaveform
import com.composables.sfsymbols.monochrome.SFWifi
import com.composables.sfsymbols.monochrome.SFWifiSlash
import com.composables.sfsymbols.monochrome.SFXmark
import com.composables.sfsymbols.monochrome.SFXmarkCircle

/**
 * The app's icons: Apple's SF Symbols, from the Jetpack_SF_Symbols port, at Bold weight. Each keeps the Material name its call sites used, so the
 * choice of symbol lives here. Under the Google theme's Material 3 design each is the matching Material Symbol (rounded) instead,
 * filled where the symbol was and outlined where it wasn't, switched with the theme at run time.
 */
object MeloIcons {
    /** Melo's own icons whatever theme the app wears, for a surface with a look of its own. */
    internal object Own {
        val Play: ImageVector get() = sfPlayArrow
        val Pause: ImageVector get() = sfPause
        val SkipNext: ImageVector get() = sfSkipNext
        val SkipPrevious: ImageVector get() = sfSkipPrevious
        val Favorite: ImageVector get() = sfFavorite
        val FavoriteBorder: ImageVector get() = sfFavoriteBorder
        val Shuffle: ImageVector get() = sfShuffle
        val Repeat: ImageVector get() = sfRepeat
        val RepeatOne: ImageVector get() = sfRepeatOne
        val Lyrics: ImageVector get() = sfLyrics
        val Lock: ImageVector get() = sfLock
        val MusicNote: ImageVector get() = sfMusicNote
    }

    val Abc: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Abc else sfAbc
    private val sfAbc: ImageVector by lazy { bold(SfSymbols.Monochrome.SFTextformat) }
    val AccountCircle: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.AccountCircle else sfAccountCircle
    private val sfAccountCircle: ImageVector by lazy { bold(SfSymbols.Monochrome.SFPersonCropCircle) }
    val Add: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Add else sfAdd
    private val sfAdd: ImageVector by lazy { bold(SfSymbols.Monochrome.SFPlus) }
    val Album: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Album else sfAlbum
    private val sfAlbum: ImageVector by lazy { bold(SfSymbols.Monochrome.SFSquareStack) }
    val ArrowBack: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.AutoMirrored.Rounded.ArrowBack else sfArrowBack
    private val sfArrowBack: ImageVector by lazy { bold(SfSymbols.Monochrome.SFChevronBackward) }
    val ArrowDownward: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.ArrowDownward else sfArrowDownward
    private val sfArrowDownward: ImageVector by lazy { bold(SfSymbols.Monochrome.SFArrowDown) }
    val ArrowBackward: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.AutoMirrored.Rounded.ArrowBack else sfArrowBackward
    private val sfArrowBackward: ImageVector by lazy { bold(SfSymbols.Monochrome.SFArrowBackward) }
    val ArrowForward: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.AutoMirrored.Rounded.ArrowForward else sfArrowForward
    private val sfArrowForward: ImageVector by lazy { bold(SfSymbols.Monochrome.SFArrowForward) }
    val Artist: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Person else sfArtist
    private val sfArtist: ImageVector by lazy { bold(SfSymbols.Monochrome.SFMusicMicrophone) }
    val Attach: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.AttachFile else sfAttach
    private val sfAttach: ImageVector by lazy { bold(SfSymbols.Monochrome.SFPaperclip) }
    val Backup: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Backup else sfBackup
    private val sfBackup: ImageVector by lazy { bold(SfSymbols.Monochrome.SFArchivebox) }
    val BatteryFull: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.BatteryFull else sfBatteryFull
    private val sfBatteryFull: ImageVector by lazy { bold(SfSymbols.Monochrome.SFBattery100percent) }
    val Block: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Block else sfBlock
    private val sfBlock: ImageVector by lazy { bold(SfSymbols.Monochrome.SFNosign) }
    val Bluetooth: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Bluetooth else sfBluetooth
    private val sfBluetooth: ImageVector by lazy { bold(SfSymbols.Monochrome.SFAntennaRadiowavesLeftAndRight) }
    val Car: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.DirectionsCar else sfCar
    private val sfCar: ImageVector by lazy { bold(SfSymbols.Monochrome.SFCar) }
    val Phone: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.PhoneAndroid else sfPhone
    private val sfPhone: ImageVector by lazy { bold(SfSymbols.Monochrome.SFIphone) }
    val BluetoothDisabled: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.BluetoothDisabled else sfBluetoothDisabled
    private val sfBluetoothDisabled: ImageVector by lazy { bold(SfSymbols.Monochrome.SFAntennaRadiowavesLeftAndRightSlash) }
    val BlurOff: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.BlurOff else sfBlurOff
    private val sfBlurOff: ImageVector by lazy { bold(SfSymbols.Monochrome.SFDrop) }
    val BrightnessHigh: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.BrightnessHigh else sfBrightnessHigh
    private val sfBrightnessHigh: ImageVector by lazy { bold(SfSymbols.Monochrome.SFSunMax) }
    val BrokenImage: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.BrokenImage else sfBrokenImage
    private val sfBrokenImage: ImageVector by lazy { bold(SfSymbols.Monochrome.SFPhoto) }
    val BugReport: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.BugReport else sfBugReport
    private val sfBugReport: ImageVector by lazy { bold(SfSymbols.Monochrome.SFLadybug) }
    val Cancel: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Cancel else sfCancel
    private val sfCancel: ImageVector by lazy { bold(SfSymbols.Monochrome.SFXmarkCircle) }
    val Carousel: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.ViewCarousel else sfCarousel
    private val sfCarousel: ImageVector by lazy { bold(SfSymbols.Monochrome.SFRectangleStack) }
    val Cast: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Cast else sfCast
    private val sfCast: ImageVector by lazy { bold(SfSymbols.Monochrome.SFAirplayAudio) }
    val Check: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Check else sfCheck
    private val sfCheck: ImageVector by lazy { bold(SfSymbols.Monochrome.SFCheckmark) }
    val CheckCircle: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.CheckCircle else sfCheckCircle
    private val sfCheckCircle: ImageVector by lazy { bold(SfSymbols.Monochrome.SFCheckmarkCircleFill) }
    val Clear: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Clear else sfClear
    private val sfClear: ImageVector by lazy { bold(SfSymbols.Monochrome.SFXmark) }
    val ClearAll: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.ClearAll else sfClearAll
    // A trash can, not a cross: a cross reads as closing the queue.
    private val sfClearAll: ImageVector by lazy { bold(SfSymbols.Monochrome.SFTrash) }
    val Close: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Close else sfClose
    private val sfClose: ImageVector by lazy { bold(SfSymbols.Monochrome.SFXmark) }
    val CloudOff: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.CloudOff else sfCloudOff
    private val sfCloudOff: ImageVector by lazy { bold(SfSymbols.Monochrome.SFIcloudSlash) }
    val CloudUpload: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.CloudUpload else sfCloudUpload
    private val sfCloudUpload: ImageVector by lazy { bold(SfSymbols.Monochrome.SFIcloudAndArrowUp) }
    val Columns: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.ViewColumn else sfColumns
    private val sfColumns: ImageVector by lazy { bold(SfSymbols.Monochrome.SFRectangleSplit3x1) }
    val Delete: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Delete else sfDelete
    private val sfDelete: ImageVector by lazy { bold(SfSymbols.Monochrome.SFTrash) }
    val DeleteSweep: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.DeleteSweep else sfDeleteSweep
    private val sfDeleteSweep: ImageVector by lazy { bold(SfSymbols.Monochrome.SFTrash) }
    val Devices: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Devices else sfDevices
    private val sfDevices: ImageVector by lazy { bold(SfSymbols.Monochrome.SFMacbookAndIphone) }
    val Cpu: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Memory else sfCpu
    private val sfCpu: ImageVector by lazy { bold(SfSymbols.Monochrome.SFCpu) }
    val Disconnect: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.LinkOff else sfDisconnect
    private val sfDisconnect: ImageVector by lazy { bold(SfSymbols.Monochrome.SFCableConnectorSlash) }
    val DoneAll: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.DoneAll else sfDoneAll
    private val sfDoneAll: ImageVector by lazy { bold(SfSymbols.Monochrome.SFChecklist) }
    val Download: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Download else sfDownload
    private val sfDownload: ImageVector by lazy { bold(SfSymbols.Monochrome.SFArrowDownCircle) }
    val DownloadDone: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.DownloadDone else sfDownloadDone
    private val sfDownloadDone: ImageVector by lazy { bold(SfSymbols.Monochrome.SFCheckmarkCircle) }
    val DownloadForOffline: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.DownloadForOffline else sfDownloadForOffline
    private val sfDownloadForOffline: ImageVector by lazy { bold(SfSymbols.Monochrome.SFArrowDownCircle) }
    val Downloaded: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.DownloadForOffline else sfDownloaded
    private val sfDownloaded: ImageVector by lazy { bold(SfSymbols.Monochrome.SFArrowDownCircleFill) }
    val DragHandle: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.DragHandle else sfDragHandle
    private val sfDragHandle: ImageVector by lazy { bold(SfSymbols.Monochrome.SFLine3Horizontal) }
    val DragIndicator: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.DragIndicator else sfDragIndicator
    private val sfDragIndicator: ImageVector by lazy { bold(SfSymbols.Monochrome.SFLine3Horizontal) }
    val Edit: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Edit else sfEdit
    private val sfEdit: ImageVector by lazy { bold(SfSymbols.Monochrome.SFPencil) }
    val ErrorOutline: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.ErrorOutline else sfErrorOutline
    private val sfErrorOutline: ImageVector by lazy { bold(SfSymbols.Monochrome.SFExclamationmarkCircle) }
    val ExpandMore: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.ExpandMore else sfExpandMore
    private val sfExpandMore: ImageVector by lazy { bold(SfSymbols.Monochrome.SFChevronDown) }
    val Explore: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Explore else sfExplore
    private val sfExplore: ImageVector by lazy { bold(SfSymbols.Monochrome.SFSquareGrid2x2) }
    val Favorite: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Favorite else sfFavorite
    private val sfFavorite: ImageVector by lazy { bold(SfSymbols.Monochrome.SFHeartFill) }
    val FavoriteBorder: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.FavoriteBorder else sfFavoriteBorder
    private val sfFavoriteBorder: ImageVector by lazy { bold(SfSymbols.Monochrome.SFHeart) }
    val Folder: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Folder else sfFolder
    private val sfFolder: ImageVector by lazy { bold(SfSymbols.Monochrome.SFFolder) }
    val FormatAlignCenter: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.FormatAlignCenter else sfFormatAlignCenter
    private val sfFormatAlignCenter: ImageVector by lazy { bold(SfSymbols.Monochrome.SFTextAligncenter) }
    val FormatAlignLeft: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.AutoMirrored.Rounded.FormatAlignLeft else sfFormatAlignLeft
    private val sfFormatAlignLeft: ImageVector by lazy { bold(SfSymbols.Monochrome.SFTextAlignleft) }
    val FormatAlignRight: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.AutoMirrored.Rounded.FormatAlignRight else sfFormatAlignRight
    private val sfFormatAlignRight: ImageVector by lazy { bold(SfSymbols.Monochrome.SFTextAlignright) }
    val Forum: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Forum else sfForum
    private val sfForum: ImageVector by lazy { bold(SfSymbols.Monochrome.SFBubbleLeftAndBubbleRight) }
    val GraphicEq: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.GraphicEq else sfGraphicEq
    private val sfGraphicEq: ImageVector by lazy { bold(SfSymbols.Monochrome.SFWaveform) }
    val Headphones: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Headphones else sfHeadphones
    private val sfHeadphones: ImageVector by lazy { bold(SfSymbols.Monochrome.SFHeadphones) }
    val History: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.History else sfHistory
    private val sfHistory: ImageVector by lazy { bold(SfSymbols.Monochrome.SFClockArrowTriangleheadCounterclockwiseRotate90) }
    val Home: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Outlined.Home else sfHome
    private val sfHome: ImageVector by lazy { bold(SfSymbols.Monochrome.SFHouse) }
    val HomeFill: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Home else sfHomeFill
    private val sfHomeFill: ImageVector by lazy { bold(SfSymbols.Monochrome.SFHouseFill) }
    val Image: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Image else sfImage
    private val sfImage: ImageVector by lazy { bold(SfSymbols.Monochrome.SFPhoto) }
    val KeyboardArrowDown: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.KeyboardArrowDown else sfKeyboardArrowDown
    private val sfKeyboardArrowDown: ImageVector by lazy { bold(SfSymbols.Monochrome.SFChevronDown) }
    val KeyboardArrowRight: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.AutoMirrored.Rounded.KeyboardArrowRight else sfKeyboardArrowRight
    private val sfKeyboardArrowRight: ImageVector by lazy { bold(SfSymbols.Monochrome.SFChevronRight) }
    val KeyboardArrowUp: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.KeyboardArrowUp else sfKeyboardArrowUp
    private val sfKeyboardArrowUp: ImageVector by lazy { bold(SfSymbols.Monochrome.SFChevronUp) }
    val Language: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Language else sfLanguage
    private val sfLanguage: ImageVector by lazy { bold(SfSymbols.Monochrome.SFGlobe) }
    val Library: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Outlined.LibraryMusic else sfLibrary
    private val sfLibrary: ImageVector by lazy { bold(SfSymbols.Monochrome.SFSquareStack) }
    val LibraryFill: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.LibraryMusic else sfLibraryFill
    private val sfLibraryFill: ImageVector by lazy { bold(SfSymbols.Monochrome.SFSquareStackFill) }
    val LibraryMusic: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.LibraryMusic else sfLibraryMusic
    private val sfLibraryMusic: ImageVector by lazy { bold(SfSymbols.Monochrome.SFMusicNoteHouse) }
    val LightMode: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.LightMode else sfLightMode
    private val sfLightMode: ImageVector by lazy { bold(SfSymbols.Monochrome.SFSunMax) }
    val Link: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Link else sfLink
    private val sfLink: ImageVector by lazy { bold(SfSymbols.Monochrome.SFLink) }
    val Lock: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Lock else sfLock
    private val sfLock: ImageVector by lazy { bold(SfSymbols.Monochrome.SFLock) }
    val Lyrics: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Lyrics else sfLyrics
    private val sfLyrics: ImageVector by lazy { bold(SfSymbols.Monochrome.SFQuoteBubble) }
    val ManageSearch: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.AutoMirrored.Rounded.ManageSearch else sfManageSearch
    private val sfManageSearch: ImageVector by lazy { bold(SfSymbols.Monochrome.SFTextMagnifyingglass) }
    val Mic: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Mic else sfMic
    private val sfMic: ImageVector by lazy { bold(SfSymbols.Monochrome.SFMicrophone) }
    val MoreHoriz: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.MoreHoriz else sfMoreHoriz
    private val sfMoreHoriz: ImageVector by lazy { bold(SfSymbols.Monochrome.SFEllipsis) }
    val MoreVert: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.MoreVert else sfMoreVert
    private val sfMoreVert: ImageVector by lazy { bold(SfSymbols.Monochrome.SFEllipsis) }
    val MusicNote: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.MusicNote else sfMusicNote
    private val sfMusicNote: ImageVector by lazy { bold(SfSymbols.Monochrome.SFMusicNote) }
    val MyLocation: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.MyLocation else sfMyLocation
    private val sfMyLocation: ImageVector by lazy { bold(SfSymbols.Monochrome.SFScope) }
    val Palette: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Palette else sfPalette
    private val sfPalette: ImageVector by lazy { bold(SfSymbols.Monochrome.SFPaintbrushPointed) }
    val Pause: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Pause else sfPause
    private val sfPause: ImageVector by lazy { bold(SfSymbols.Monochrome.SFPauseFill) }
    val Person: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Person else sfPerson
    private val sfPerson: ImageVector by lazy { bold(SfSymbols.Monochrome.SFPerson) }
    val PlayArrow: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.PlayArrow else sfPlayArrow
    private val sfPlayArrow: ImageVector by lazy { bold(SfSymbols.Monochrome.SFPlayFill) }
    val PlayCircle: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.PlayCircle else sfPlayCircle
    private val sfPlayCircle: ImageVector by lazy { bold(SfSymbols.Monochrome.SFPlayCircle) }
    val PlaylistAdd: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.AutoMirrored.Rounded.PlaylistAdd else sfPlaylistAdd
    private val sfPlaylistAdd: ImageVector by lazy { bold(SfSymbols.Monochrome.SFTextBadgePlus) }
    val PlaylistPlay: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.AutoMirrored.Rounded.PlaylistPlay else sfPlaylistPlay
    private val sfPlaylistPlay: ImageVector by lazy { bold(SfSymbols.Monochrome.SFTextLineFirstAndArrowtriangleForward) }
    val PowerSettingsNew: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.PowerSettingsNew else sfPowerSettingsNew
    private val sfPowerSettingsNew: ImageVector by lazy { bold(SfSymbols.Monochrome.SFPower) }
    val PushPin: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Outlined.PushPin else sfPushPin
    private val sfPushPin: ImageVector by lazy { bold(SfSymbols.Monochrome.SFPin) }
    val PushPinFill: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.PushPin else sfPushPinFill
    private val sfPushPinFill: ImageVector by lazy { bold(SfSymbols.Monochrome.SFPinFill) }
    val Quality: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.HighQuality else sfQuality
    val Automatic: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.AutoAwesome else sfQuality
    private val sfQuality: ImageVector by lazy { bold(SfSymbols.Monochrome.SFSparkles) }
    val QueueMusic: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.AutoMirrored.Rounded.QueueMusic else sfQueueMusic
    private val sfQueueMusic: ImageVector by lazy { bold(SfSymbols.Monochrome.SFListBullet) }
    val Infinity: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.AllInclusive else sfInfinity
    private val sfInfinity: ImageVector by lazy { bold(SfSymbols.Monochrome.SFInfinity) }
    val Radio: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Radio else sfRadio
    private val sfRadio: ImageVector by lazy { bold(SfSymbols.Monochrome.SFDotRadiowavesLeftAndRight) }
    val Refresh: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Refresh else sfRefresh
    private val sfRefresh: ImageVector by lazy { bold(SfSymbols.Monochrome.SFArrowClockwise) }
    val RemoveDone: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.RemoveDone else sfRemoveDone
    private val sfRemoveDone: ImageVector by lazy { bold(SfSymbols.Monochrome.SFXmarkCircle) }
    val Repeat: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Repeat else sfRepeat
    private val sfRepeat: ImageVector by lazy { bold(SfSymbols.Monochrome.SFRepeat) }
    val RepeatOne: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.RepeatOne else sfRepeatOne
    private val sfRepeatOne: ImageVector by lazy { bold(SfSymbols.Monochrome.SFRepeat1) }
    val Restore: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Restore else sfRestore
    private val sfRestore: ImageVector by lazy { bold(SfSymbols.Monochrome.SFArrowCounterclockwise) }
    val Rows: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.ViewAgenda else sfRows
    private val sfRows: ImageVector by lazy { bold(SfSymbols.Monochrome.SFListBulletRectangle) }
    val Save: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Save else sfSave
    private val sfSave: ImageVector by lazy { bold(SfSymbols.Monochrome.SFSquareAndArrowDown) }
    val Schedule: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Schedule else sfSchedule
    private val sfSchedule: ImageVector by lazy { bold(SfSymbols.Monochrome.SFClock) }
    val Search: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Search else sfSearch
    private val sfSearch: ImageVector by lazy { bold(SfSymbols.Monochrome.SFMagnifyingglass) }
    val SearchOff: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.SearchOff else sfSearchOff
    private val sfSearchOff: ImageVector by lazy { bold(SfSymbols.Monochrome.SFMagnifyingglass) }
    val Settings: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Settings else sfSettings
    private val sfSettings: ImageVector by lazy { bold(SfSymbols.Monochrome.SFGearshape) }
    val Share: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Share else sfShare
    private val sfShare: ImageVector by lazy { bold(SfSymbols.Monochrome.SFSquareAndArrowUp) }
    val ShowChart: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.AutoMirrored.Rounded.ShowChart else sfShowChart
    private val sfShowChart: ImageVector by lazy { bold(SfSymbols.Monochrome.SFChartLineUptrendXyaxis) }
    val Shuffle: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Shuffle else sfShuffle
    private val sfShuffle: ImageVector by lazy { bold(SfSymbols.Monochrome.SFShuffle) }
    val SignalCellularAlt: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.SignalCellularAlt else sfSignalCellularAlt
    private val sfSignalCellularAlt: ImageVector by lazy { bold(SfSymbols.Monochrome.SFCellularbars) }
    val SkipNext: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.SkipNext else sfSkipNext
    private val sfSkipNext: ImageVector by lazy { bold(SfSymbols.Monochrome.SFForwardEndFill) }
    val FastForward: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.FastForward else sfFastForward
    private val sfFastForward: ImageVector by lazy { bold(SfSymbols.Monochrome.SFForwardFill) }
    val Rewind: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.FastRewind else sfRewind
    private val sfRewind: ImageVector by lazy { bold(SfSymbols.Monochrome.SFBackwardFill) }
    val SkipPrevious: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.SkipPrevious else sfSkipPrevious
    private val sfSkipPrevious: ImageVector by lazy { bold(SfSymbols.Monochrome.SFBackwardEndFill) }
    val Sort: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.AutoMirrored.Rounded.Sort else sfSort
    private val sfSort: ImageVector by lazy { bold(SfSymbols.Monochrome.SFArrowUpArrowDown) }
    val Speaker: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Speaker else sfSpeaker
    private val sfSpeaker: ImageVector by lazy { bold(SfSymbols.Monochrome.SFHifispeaker) }
    val Star: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Star else sfStar
    private val sfStar: ImageVector by lazy { bold(SfSymbols.Monochrome.SFStarFill) }
    val StarBorder: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.StarBorder else sfStarBorder
    private val sfStarBorder: ImageVector by lazy { bold(SfSymbols.Monochrome.SFStar) }
    val Storage: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Storage else sfStorage
    private val sfStorage: ImageVector by lazy { bold(SfSymbols.Monochrome.SFInternaldrive) }
    val Style: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Style else sfStyle
    private val sfStyle: ImageVector by lazy { bold(SfSymbols.Monochrome.SFPaintbrushPointed) }
    val ColorPalette: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.ColorLens else sfColorPalette
    private val sfColorPalette: ImageVector by lazy { bold(SfSymbols.Monochrome.SFPaintpalette) }
    val Artwork: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Photo else sfArtwork
    private val sfArtwork: ImageVector by lazy { bold(SfSymbols.Monochrome.SFPhotoArtframe) }
    val Gradient: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Gradient else sfGradient
    private val sfGradient: ImageVector by lazy { bold(SfSymbols.Monochrome.SFSquareBottomhalfFilled) }
    val Backdrop: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Wallpaper else sfBackdrop
    private val sfBackdrop: ImageVector by lazy { bold(SfSymbols.Monochrome.SFPhotoOnRectangle) }
    val Tag: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Tag else sfTag
    private val sfTag: ImageVector by lazy { bold(SfSymbols.Monochrome.SFTag) }
    val SurroundSound: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.SurroundSound else sfSurroundSound
    private val sfSurroundSound: ImageVector by lazy { bold(SfSymbols.Monochrome.SFHifispeaker) }
    val SwapHoriz: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.SwapHoriz else sfSwapHoriz
    private val sfSwapHoriz: ImageVector by lazy { bold(SfSymbols.Monochrome.SFArrowLeftArrowRight) }
    val SwapVert: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.SwapVert else sfSwapVert
    private val sfSwapVert: ImageVector by lazy { bold(SfSymbols.Monochrome.SFArrowUpArrowDown) }
    val SwipeLeft: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.SwipeLeft else sfSwipeLeft
    private val sfSwipeLeft: ImageVector by lazy { bold(SfSymbols.Monochrome.SFHandPointLeft) }
    val Tab: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Tab else sfTab
    private val sfTab: ImageVector by lazy { bold(SfSymbols.Monochrome.SFMacwindow) }
    val TableChart: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.TableChart else sfTableChart
    private val sfTableChart: ImageVector by lazy { bold(SfSymbols.Monochrome.SFTablecells) }
    val Timer: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Timer else sfTimer
    private val sfTimer: ImageVector by lazy { bold(SfSymbols.Monochrome.SFTimer) }
    val Speed: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Speed else sfSpeed
    private val sfSpeed: ImageVector by lazy { bold(SfSymbols.Monochrome.SFGaugeWithNeedle) }
    val PodcastSpeed: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Podcasts else sfMic
    val SkipSilence: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.FastForward else sfSkipSilence
    private val sfSkipSilence: ImageVector by lazy { bold(SfSymbols.Monochrome.SFWaveformSlash) }
    val Minus: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Remove else sfMinus
    private val sfMinus: ImageVector by lazy { bold(SfSymbols.Monochrome.SFMinus) }
    val TouchApp: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.TouchApp else sfTouchApp
    private val sfTouchApp: ImageVector by lazy { bold(SfSymbols.Monochrome.SFHandTap) }
    val Translate: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Translate else sfTranslate
    private val sfTranslate: ImageVector by lazy { bold(SfSymbols.Monochrome.SFCharacterBubble) }
    val Tune: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Tune else sfTune
    private val sfTune: ImageVector by lazy { bold(SfSymbols.Monochrome.SFSliderHorizontal3) }
    val Tv: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Tv else sfTv
    private val sfTv: ImageVector by lazy { bold(SfSymbols.Monochrome.SFTv) }
    val Undo: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.AutoMirrored.Rounded.Undo else sfUndo
    private val sfUndo: ImageVector by lazy { bold(SfSymbols.Monochrome.SFArrowUturnBackward) }
    val UnfoldMore: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.UnfoldMore else sfUnfoldMore
    private val sfUnfoldMore: ImageVector by lazy { bold(SfSymbols.Monochrome.SFChevronUpChevronDown) }
    val UploadFile: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.UploadFile else sfUploadFile
    private val sfUploadFile: ImageVector by lazy { bold(SfSymbols.Monochrome.SFArrowUpDocument) }
    val Vibration: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Vibration else sfVibration
    private val sfVibration: ImageVector by lazy { bold(SfSymbols.Monochrome.SFIphoneRadiowavesLeftAndRight) }
    val ViewQuilt: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Dashboard else sfViewQuilt
    private val sfViewQuilt: ImageVector by lazy { bold(SfSymbols.Monochrome.SFRectangle3Group) }
    val Visibility: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Visibility else sfVisibility
    private val sfVisibility: ImageVector by lazy { bold(SfSymbols.Monochrome.SFEye) }
    val VisibilityOff: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.VisibilityOff else sfVisibilityOff
    private val sfVisibilityOff: ImageVector by lazy { bold(SfSymbols.Monochrome.SFEyeSlash) }
    val VolumeDown: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.AutoMirrored.Rounded.VolumeDown else sfVolumeDown
    private val sfVolumeDown: ImageVector by lazy { bold(SfSymbols.Monochrome.SFSpeakerWave1) }
    val VolumeUp: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.AutoMirrored.Rounded.VolumeUp else sfVolumeUp
    private val sfVolumeUp: ImageVector by lazy { bold(SfSymbols.Monochrome.SFSpeakerWave2) }
    val Wifi: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.Wifi else sfWifi
    private val sfWifi: ImageVector by lazy { bold(SfSymbols.Monochrome.SFWifi) }
    val WifiOff: ImageVector get() = if (MeloDesign.material) androidx.compose.material.icons.Icons.Rounded.WifiOff else sfWifiOff
    private val sfWifiOff: ImageVector by lazy { bold(SfSymbols.Monochrome.SFWifiSlash) }

    /** The icon drawables still named by resource id (tab bar, player toggles), drawn as their symbol. */
    private val drawables: Map<Int, () -> ImageVector> by lazy {
        mapOf(
            R.drawable.home_24_rounded_filled to { HomeFill },
            R.drawable.ic_explore_24 to { Explore },
            R.drawable.outline_high_quality_24 to { Quality },
            R.drawable.outline_restart_alt_24 to { Restore },
            R.drawable.outline_save_24 to { Save },
            R.drawable.round_favorite_24 to { Favorite },
            R.drawable.round_library_music_24 to { LibraryFill },
            R.drawable.rounded_album_24 to { Album },
            R.drawable.rounded_artist_24 to { Artist },
            R.drawable.rounded_attach_file_24 to { Attach },
            R.drawable.rounded_bluetooth_24 to { Bluetooth },
            R.drawable.rounded_broken_image_24 to { BrokenImage },
            R.drawable.rounded_cast_24 to { Cast },
            R.drawable.rounded_close_24 to { Close },
            R.drawable.rounded_favorite_24 to { FavoriteBorder },
            R.drawable.rounded_headphones_24 to { Headphones },
            R.drawable.rounded_home_24 to { Home },
            R.drawable.rounded_keyboard_arrow_down_24 to { KeyboardArrowDown },
            R.drawable.rounded_library_music_24 to { Library },
            R.drawable.rounded_lyrics_24 to { Lyrics },
            R.drawable.rounded_manage_search_24 to { ManageSearch },
            R.drawable.rounded_mimo_disconnect_24 to { Disconnect },
            R.drawable.rounded_music_note_24 to { MusicNote },
            R.drawable.rounded_queue_music_24 to { QueueMusic },
            R.drawable.rounded_repeat_24 to { Repeat },
            R.drawable.rounded_repeat_one_24 to { RepeatOne },
            R.drawable.rounded_search_24 to { Search },
            R.drawable.rounded_settings_24 to { Settings },
            R.drawable.rounded_shuffle_24 to { Shuffle },
            R.drawable.rounded_touch_app_24 to { TouchApp },
            R.drawable.rounded_upload_file_24 to { UploadFile },
            R.drawable.rounded_view_carousel_24 to { Carousel },
            R.drawable.rounded_view_column_24 to { Columns },
            R.drawable.rounded_view_week_24 to { Rows },
            R.drawable.rounded_volume_down_24 to { VolumeDown },
            R.drawable.rounded_volume_up_24 to { VolumeUp },
            R.drawable.rounded_wifi_24 to { Wifi },
            R.drawable.tab_24 to { Tab },
        )
    }

    fun forDrawable(@DrawableRes id: Int): ImageVector? = drawables[id]?.invoke()

    // ---- Bold weight ----

    /** Added to every line, in the symbols' own units: Regular's ~1.7 to Bold's ~2.6. */
    private const val BOLD_STROKE = 0.9f

    /**
     * The port cuts every symbol to its own bounds; drawn as it comes, each would stretch to fill
     * its box. Apple sets them all at one point size instead, and so does this: every symbol sits
     * centred on one square canvas of [CANVAS] units, at the units it was drawn in, and only one
     * too large for the canvas is scaled to fit.
     */
    private const val CANVAS = 31f

    private fun bold(regular: ImageVector): ImageVector {
        val pad = BOLD_STROKE / 2f
        val width = regular.viewportWidth + pad * 2f
        val height = regular.viewportHeight + pad * 2f
        val fit = minOf(1f, CANVAS / width, CANVAS / height)
        return ImageVector.Builder(
            name = regular.name + ".bold",
            defaultWidth = 24.dp, defaultHeight = 24.dp,
            viewportWidth = CANVAS, viewportHeight = CANVAS,
            autoMirror = regular.autoMirror,
        ).apply {
            addGroup(
                translationX = (CANVAS - width * fit) / 2f + pad * fit,
                translationY = (CANVAS - height * fit) / 2f + pad * fit,
                scaleX = fit, scaleY = fit,
            )
            copyInto(this, regular.root)
            clearGroup()
        }.build()
    }

    /** Every node of [group], fully opaque and traced with [BOLD_STROKE] more line in its own colour. */
    private fun copyInto(builder: ImageVector.Builder, group: VectorGroup) {
        for (node in group) {
            when (node) {
                is VectorGroup -> {
                    builder.addGroup(
                        name = node.name, rotate = node.rotation, pivotX = node.pivotX, pivotY = node.pivotY,
                        scaleX = node.scaleX, scaleY = node.scaleY,
                        translationX = node.translationX, translationY = node.translationY,
                        clipPathData = node.clipPathData,
                    )
                    copyInto(builder, node)
                    builder.clearGroup()
                }
                is VectorPath -> builder.addPath(
                    pathData = node.pathData, pathFillType = node.pathFillType, name = node.name,
                    fill = node.fill, fillAlpha = 1f,
                    stroke = node.stroke ?: node.fill, strokeAlpha = 1f,
                    strokeLineWidth = node.strokeLineWidth + BOLD_STROKE,
                    strokeLineCap = node.strokeLineCap, strokeLineJoin = StrokeJoin.Round,
                    strokeLineMiter = node.strokeLineMiter,
                )
            }
        }
    }
}

/** [painterResource], except an icon drawable [MeloIcons] knows is drawn as its SF Symbol. */
@Composable
fun meloPainter(@DrawableRes id: Int): Painter {
    val symbol = remember(id) { MeloIcons.forDrawable(id) }
    return if (symbol != null) rememberVectorPainter(symbol) else painterResource(id)
}
