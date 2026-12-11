package sk.perun.weather.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.toPath
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.max

/**
 * The outline icons of the app, the widgets and the notifications, in one place. 24 x 24 grid; every drawing is fitted
 * to its key shape (circle 20, square 18, landscape 20 x 16, portrait 16 x 20; the plants 20 x 20), so that icons of one
 * size look equally large. The line is 1.75 of the grid (0.073 of the size, as in the expanded day of the Forecast
 * screen) and at least 1.0 dp; details keep at least three quarters of it.
 */
internal class GlyphLayer(data:String,val weight:Float=1f,val fill:Boolean=false,val muted:Boolean=false,val turns:Boolean=false) {
    val path:Path=PathParser().parsePathString(data).toNodes().toPath()
}
private fun L(data:String,weight:Float=1f,fill:Boolean=false,muted:Boolean=false,turns:Boolean=false)=GlyphLayer(data,weight,fill,muted,turns)

// The paths of the nearby event glyphs, shared with the map page (events_map.html draws the same strings on the map and
// gets them in the popups), so the pills, the cards, the map and its bubbles cannot drift apart.
internal const val QuakeGlyphD="M 2.88,12 L 6.9,12 L 8.6,7.2 L 11,17.6 L 13.4,4.4 L 15.5,15.4 L 17.1,12 L 21.12,12"
internal const val BoltGlyphD="M 13.6,2.5 L 5.8,13.4 L 11.4,13.4 L 10.4,21.5 L 18.2,10.6 L 12.6,10.6 Z"
internal const val FireGlyphD="M 12,21.5 C 8.4,21.5 5.8,18.9 5.8,15.4 C 5.8,11.6 8.7,9.6 9.6,5.2 C 11.6,6.8 12.6,8.5 12.8,10.6 C 13.9,9.7 14.5,8.4 14.6,7 C 17,8.9 18.2,12 18.2,15.4 C 18.2,18.9 15.6,21.5 12,21.5 Z"

// GDACS disasters. Outlines: a volcano with a wisp of smoke, a roof above two waves. Filled: the cyclone (a pinwheel with an eye;
// the eye runs against the outline, so it stays a hole) and the three exclamation marks of the type pill.
internal const val VolcanoGlyphD="M 2.9,19.6 L 8.1,10.6 L 10.1,12.4 L 13.9,12.4 L 15.9,10.6 L 21.1,19.6 M 12,9.4 C 9.9,7.7 14.1,6.1 12,3.9"
internal const val FloodGlyphD="M 6.5,12.3 L 12,6.6 L 17.5,12.3 M 2.9,16.2 C 4.54,15.1 5.81,15.1 7.45,16.2 C 9.09,17.3 10.36,17.3 12,16.2 C 13.64,15.1 14.91,15.1 16.55,16.2 C 18.19,17.3 19.46,17.3 21.1,16.2 M 2.9,20.1 C 4.54,19 5.81,19 7.45,20.1 C 9.09,21.2 10.36,21.2 12,20.1 C 13.64,19 14.91,19 16.55,20.1 C 18.19,21.2 19.46,21.2 21.1,20.1"
internal const val CycloneGlyphD="M 18.36,4.42 L 19.29,5.88 L 19.91,7.43 L 20.23,9.01 L 20.25,10.55 L 19.99,12 L 19.49,13.32 L 18.79,14.47 L 17.93,15.42 L 16.95,16.15 L 15.91,16.66 L 14.85,16.94 L 16.12,16.91 L 17.54,16.65 L 19.01,16.05 L 20.44,15.07 L 21.75,13.72 L 20.94,15.26 L 19.91,16.57 L 18.71,17.63 L 17.38,18.41 L 16,18.92 L 14.6,19.15 L 13.26,19.12 L 12,18.85 L 10.88,18.37 L 9.92,17.72 L 9.15,16.94 L 9.81,18.03 L 10.74,19.12 L 12,20.09 L 13.56,20.85 L 15.39,21.3 L 13.65,21.37 L 12,21.14 L 10.48,20.62 L 9.14,19.87 L 8,18.92 L 7.11,17.83 L 6.46,16.65 L 6.07,15.42 L 5.93,14.21 L 6.01,13.06 L 6.3,12 L 5.68,13.11 L 5.2,14.47 L 4.99,16.05 L 5.12,17.78 L 5.64,19.58 L 4.71,18.12 L 4.09,16.57 L 3.77,14.99 L 3.75,13.45 L 4.01,12 L 4.51,10.68 L 5.21,9.53 L 6.07,8.58 L 7.05,7.85 L 8.09,7.34 L 9.15,7.06 L 7.88,7.09 L 6.46,7.35 L 4.99,7.95 L 3.56,8.93 L 2.25,10.28 L 3.06,8.74 L 4.09,7.43 L 5.29,6.37 L 6.62,5.59 L 8,5.08 L 9.4,4.85 L 10.74,4.88 L 12,5.15 L 13.12,5.63 L 14.08,6.28 L 14.85,7.06 L 14.19,5.97 L 13.26,4.88 L 12,3.91 L 10.44,3.15 L 8.61,2.7 L 10.35,2.63 L 12,2.86 L 13.52,3.38 L 14.86,4.13 L 16,5.08 L 16.89,6.17 L 17.54,7.35 L 17.93,8.58 L 18.07,9.79 L 17.99,10.94 L 17.7,12 L 18.32,10.89 L 18.8,9.53 L 19.01,7.95 L 18.88,6.22 Z M 14.5,12 C 14.5,10.62 13.38,9.5 12,9.5 C 10.62,9.5 9.5,10.62 9.5,12 C 9.5,13.38 10.62,14.5 12,14.5 C 13.38,14.5 14.5,13.38 14.5,12 Z"
internal const val DisasterGlyphD="M 3.9,5.6 C 3.9,4.5 4.8,3.6 5.9,3.6 C 7,3.6 7.9,4.5 7.9,5.6 L 7.9,12.6 C 7.9,13.7 7,14.6 5.9,14.6 C 4.8,14.6 3.9,13.7 3.9,12.6 Z M 3.9,18.6 C 3.9,17.5 4.8,16.6 5.9,16.6 C 7,16.6 7.9,17.5 7.9,18.6 C 7.9,19.7 7,20.6 5.9,20.6 C 4.8,20.6 3.9,19.7 3.9,18.6 Z M 10,5.6 C 10,4.5 10.9,3.6 12,3.6 C 13.1,3.6 14,4.5 14,5.6 L 14,12.6 C 14,13.7 13.1,14.6 12,14.6 C 10.9,14.6 10,13.7 10,12.6 Z M 10,18.6 C 10,17.5 10.9,16.6 12,16.6 C 13.1,16.6 14,17.5 14,18.6 C 14,19.7 13.1,20.6 12,20.6 C 10.9,20.6 10,19.7 10,18.6 Z M 16.1,5.6 C 16.1,4.5 17,3.6 18.1,3.6 C 19.2,3.6 20.1,4.5 20.1,5.6 L 20.1,12.6 C 20.1,13.7 19.2,14.6 18.1,14.6 C 17,14.6 16.1,13.7 16.1,12.6 Z M 16.1,18.6 C 16.1,17.5 17,16.6 18.1,16.6 C 19.2,16.6 20.1,17.5 20.1,18.6 C 20.1,19.7 19.2,20.6 18.1,20.6 C 17,20.6 16.1,19.7 16.1,18.6 Z"

internal enum class Glyph(val line:Float,private val make:()->List<GlyphLayer>) {
    Temp(1f,{ listOf(L("M 10.03,4.85 a 1.97,1.97 0 0,1 3.95,0 l 0,8.88 a 3.95,3.95 0 1,1 -3.95,0 Z")) }),
    Rain(1f,{ listOf(L("M 12,2.88 C 12,2.88 5.61,10.18 5.61,14.74 a 6.39,6.39 0 0,0 12.78,0 C 18.39,10.18 12,2.88 12,2.88 Z")) }),
    Snow(1f,{ listOf(L("M 12,3.88 l 0,16.25 M 4.96,7.94 l 14.08,8.12 M 4.96,16.06 l 14.08,-8.12")) }),
    Wind(1f,{ listOf(L("M 3.88,9.29 l 9.93,0 a 2.71,2.71 0 1,0 -2.71,-2.71 M 3.88,14.71 l 13.54,0 a 2.71,2.71 0 1,1 -2.71,2.71 M 3.88,12 l 6.32,0")) }),
    Uv(1f,{ listOf(L("M 12,2.79 l 0,1.14 M 6.82,7.96 l 1.14,0 M 16.04,7.96 l 1.14,0 M 8.34,4.31 l 0.81,0.81 M 15.66,4.31 l -0.81,0.81 M 8.34,11.62 l 0.81,-0.81 M 15.66,11.62 l -0.81,-0.81M 9.89,7.96 A 2.11,2.11 0 1,0 14.11,7.96 A 2.11,2.11 0 1,0 9.89,7.96 ZM 6.3,14.46 l 0,4.47 a 2.19,2.19 0 0,0 4.39,0 l 0,-4.47 M 12.88,14.46 l 2.41,6.67 l 2.41,-6.67")) }),
    Humidity(1f,{ listOf(L("M 12,2.88 C 12,2.88 5.61,10.18 5.61,14.74 a 6.39,6.39 0 0,0 12.78,0 C 18.39,10.18 12,2.88 12,2.88 Z"),L("M 8.49,12.73 A 1.14,1.14 0 0,0 10.77,12.73 A 1.14,1.14 0 0,0 8.49,12.73 ZM 13.23,17.11 A 1.14,1.14 0 0,0 15.51,17.11 A 1.14,1.14 0 0,0 13.23,17.11 Z",0.75f),L("M 9.72,17.57 L 14.28,12.27")) }),
    Dew(1f,{ listOf(L("M 6.61,14.09 L 6.61,5.07 A 1.93,1.93 0 0,1 10.46,5.07 L 10.46,14.09 A 3.66,3.66 0 1,1 6.61,14.09 ZM 8.53,17.2 L 8.53,10.36"),L("M 6.9,17.2 A 1.64,1.64 0 1,0 10.17,17.2 A 1.64,1.64 0 1,0 6.9,17.2 ZM 16.72,4.59 C 16.72,4.59 13.54,8.15 13.54,10.84 A 3.18,3.18 0 0,0 19.9,10.84 C 19.9,8.15 16.72,4.59 16.72,4.59 Z",fill=true)) }),
    Gust(1f,{ listOf(L("M 3.88,9.64 L 12.12,9.64 C 15.81,9.64 15.81,4.54 12.82,4.54 C 11.25,4.54 10.55,5.72 10.55,6.82 M 6.23,12 L 17.06,12 C 20.99,12 20.99,6.66 17.77,6.66 C 16.44,6.66 15.81,7.76 15.81,8.86 M 3.88,14.36 L 16.67,14.36 C 20.75,14.36 20.75,19.46 17.61,19.46 C 16.12,19.46 15.34,18.28 15.34,17.18")) }),
    Cloud(1f,{ listOf(L("M 6.03,17.95 C 1.82,17.95 1.82,11.22 6.03,11.22 C 6.03,4.49 15.28,4.49 16.12,10.38 C 22.01,9.54 22.85,17.95 17.8,17.95 Z")) }),
    Visibility(1f,{ listOf(L("M 2.88,12 C 7.44,2.88 16.56,2.88 21.12,12 C 16.56,21.12 7.44,21.12 2.88,12 Z"),L("M 8.81,12 A 3.19,3.19 0 0,0 15.19,12 A 3.19,3.19 0 0,0 8.81,12 Z",fill=true)) }),
    Pressure(1f,{ listOf(L("M 2.83,12 A 9.17,9.17 0 0,0 21.17,12 A 9.17,9.17 0 0,0 2.83,12 ZM 12,12 L 16.4,7.6"),L("M 10.44,12 A 1.56,1.56 0 1,0 13.56,12 A 1.56,1.56 0 1,0 10.44,12 Z",fill=true)) }),
    Umbrella(1f,{ listOf(L("M 3.02,12.14 a 8.98,8.98 0 0,1 17.95,0 Z",fill=true),L("M 12,12.14 l 0,5.86 a 1.98,1.98 0 0,1 -3.97,0")) }),
    Trend(1f,{ listOf(L("M 2.61,12 A 9.39,9.39 0 0,0 21.39,12 A 9.39,9.39 0 0,0 2.61,12 Z",0.75f,muted=true),L("M 5.74,12 l 12.52,0 M 13.79,7.53 l 4.47,4.47 l -4.47,4.47",turns=true)) }),
    EyeTile(1f,{ listOf(L("M 3.09,12 C 5.77,6.66 9.33,4.88 12,4.88 s 6.23,1.78 8.91,7.12 c -2.67,5.34 -6.23,7.12 -8.91,7.12 s -6.23,-1.78 -8.91,-7.12 Z",muted=true),L("M 8.44,12 A 3.56,3.56 0 0,0 15.56,12 A 3.56,3.56 0 0,0 8.44,12 Z",fill=true)) }),
    SkyNoon(1f,{ listOf(L("M 3.27,19.12 l 17.47,0 M 4.65,19.12 a 7.35,7.35 0 0,1 14.71,0 M 12,4.88 l 0,2.3"),L("M 9.24,11.77 A 2.76,2.76 0 0,0 14.76,11.77 A 2.76,2.76 0 0,0 9.24,11.77 Z",fill=true)) }),
    SkyDayLength(1f,{ listOf(L("M 2.88,12 A 9.12,9.12 0 0,0 21.12,12 A 9.12,9.12 0 0,0 2.88,12 ZM 12,6.93 l 0,5.07 l 3.04,2.03")) }),
    SkyLonger(1f,{ listOf(L("M 2.88,17.07 l 6.08,-6.08 l 4.06,4.06 l 8.11,-8.11 M 15.04,6.93 l 6.08,0 l 0,6.08")) }),
    SkyShorter(1f,{ listOf(L("M 2.88,6.93 l 6.08,6.08 l 4.06,-4.06 l 8.11,8.11 M 15.04,17.07 l 6.08,0 l 0,-6.08")) }),
    SkyMoonUp(1f,{ listOf(L("M 2.88,18.48 l 18.25,0M 7.68,9.84 A 4.32,4.32 0 0,0 16.32,9.84 A 4.32,4.32 0 0,0 7.68,9.84 Z")) }),
    AqIndex(1f,{ listOf(L("M 2.88,16.05 a 9.12,9.12 0 0,1 18.25,0M 12,16.05 L 17.13,8.64"),L("M 9.95,16.05 A 2.05,2.05 0 1,0 14.05,16.05 A 2.05,2.05 0 1,0 9.95,16.05 Z",fill=true)) }),
    AqPm25(1f,{ listOf(L("M 8.91,11.36 A 3.09,3.09 0 1,0 15.09,11.36 A 3.09,3.09 0 1,0 8.91,11.36 ZM 3,5.57 A 1.93,1.93 0 0,0 6.86,5.57 A 1.93,1.93 0 0,0 3,5.57 ZM 17.14,6.21 A 1.93,1.93 0 0,0 21,6.21 A 1.93,1.93 0 0,0 17.14,6.21 ZM 4.29,18.43 A 1.93,1.93 0 0,0 8.14,18.43 A 1.93,1.93 0 0,0 4.29,18.43 ZM 16.89,17.14 A 1.54,1.54 0 1,0 19.97,17.14 A 1.54,1.54 0 1,0 16.89,17.14 Z",fill=true)) }),
    AqPm10(1f,{ listOf(L("M 3,8.04 A 4.28,4.28 0 1,0 11.56,8.04 A 4.28,4.28 0 1,0 3,8.04 ZM 11.18,16.22 A 4.91,4.91 0 1,0 21,16.22 A 4.91,4.91 0 1,0 11.18,16.22 Z"),L("M 1.99,18.73 A 2.14,2.14 0 1,0 6.27,18.73 A 2.14,2.14 0 1,0 1.99,18.73 ZM 16.09,3.63 A 1.89,1.89 0 0,0 19.87,3.63 A 1.89,1.89 0 0,0 16.09,3.63 Z",fill=true)) }),
    AqNo2(1f,{ listOf(L("M 2.88,14.38 l 0,-4.06 l 2.03,-4.06 l 14.19,0 l 2.03,4.06 l 0,4.06 z M 2.88,10.33 l 18.25,0M 5.61,15.9 A 1.82,1.82 0 1,0 9.26,15.9 A 1.82,1.82 0 1,0 5.61,15.9 ZM 14.74,15.9 A 1.82,1.82 0 1,0 18.39,15.9 A 1.82,1.82 0 1,0 14.74,15.9 Z")) }),
    AqO3(1f,{ listOf(L("M 3.88,20.12 a 8.12,8.12 0 0,1 16.25,0M 9.11,11.1 A 2.89,2.89 0 1,0 14.89,11.1 A 2.89,2.89 0 1,0 9.11,11.1 ZM 12,3.88 l 0,1.35 M 5.23,6.58 l 1.08,1.08 M 18.77,6.58 l -1.08,1.08")) }),
    AqSo2(1f,{ listOf(L("M 4.42,20.12 L 4.42,10.38 l 5.42,3.25 l 0,-3.25 l 5.42,3.25 L 15.25,3.88 l 4.33,0 l 0,16.25 z")) }),
    AqCo(1f,{ listOf(L("M 12,2.88 c 1.22,4.87 6.08,6.08 6.08,12.17 a 6.08,6.08 0 0,1 -12.17,0 c 0,-2.43 1.22,-3.65 2.43,-4.87 c 0,2.43 1.22,3.65 2.43,3.65 c 0,-3.65 -1.22,-6.08 1.22,-10.95 z")) }),
    AqPollen(1f,{ listOf(L("M 9.39,12 A 2.61,2.61 0 1,0 14.61,12 A 2.61,2.61 0 1,0 9.39,12 Z",fill=true),L("M 16.28,12 A 2.42,2.42 0 0,0 21.12,12 A 2.42,2.42 0 0,0 16.28,12 ZM 12.93,17.81 A 2.42,2.42 0 1,0 17.77,17.81 A 2.42,2.42 0 1,0 12.93,17.81 ZM 6.23,17.81 A 2.42,2.42 0 1,0 11.07,17.81 A 2.42,2.42 0 1,0 6.23,17.81 ZM 2.88,12 A 2.42,2.42 0 1,0 7.72,12 A 2.42,2.42 0 1,0 2.88,12 ZM 6.23,6.19 A 2.42,2.42 0 1,0 11.07,6.19 A 2.42,2.42 0 1,0 6.23,6.19 ZM 12.93,6.19 A 2.42,2.42 0 1,0 17.77,6.19 A 2.42,2.42 0 1,0 12.93,6.19 Z")) }),
    PlantAlder(.85f,{ listOf(L("M 4.32,18.51 L 14.95,7.88 M 6.97,15.85 l 0.44,-3.54 M 7.86,14.97 c 2.66,-1.77 6.2,-0.89 7.09,0.89 M 10.52,12.31 C 6.97,8.77 8.74,3.45 12.29,3.01 c 1.77,-0.44 3.54,-0.27 4.43,0.18 l -0.53,2.48 l 2.48,-0.44 c 3.1,4.43 -1.42,9.74 -8.15,7.09 z M 10.52,14.52 c 1.24,0.35 1.51,1.51 1.24,2.66 M 11.76,17.18 c -1.77,-0.89 -2.57,1.59 -1.95,3.19 c 0.53,1.51 2.13,0.97 2.57,-0.97 c 0.18,-0.89 0.09,-1.77 -0.62,-2.21 z M 14.95,15.85 c 1.33,-1.42 3.99,1.51 2.75,2.66 c -1.15,1.06 -3.99,-1.33 -2.75,-2.66 z")) }),
    PlantBirch(.85f,{ listOf(L("M 11.58,21.26 c 0.84,-2.52 1.18,-5.89 0.67,-11.78 M 12,17.22 C 7.37,19.91 5.1,18.73 4.01,14.52 l 1.51,0.34 l -0.76,-3.28 l 1.26,0.42 l 0.5,-2.95 l 1.26,0.67 L 9.05,6.11 l 0.93,0.76 L 11.58,2.74 l 1.94,3.7 l 0.84,-0.59 l 1.68,2.86 l 0.93,-0.76 l 1.51,3.7 l 1.01,-0.59 l 0.25,3.37 l -0.93,0.17 l 1.18,0.17 c -0.84,4.12 -3.37,4.63 -7.99,2.44 z")) }),
    PlantGrass(.85f,{ listOf(L("M 10.77,21.26 C 10.6,16.32 9.37,11.38 6.65,4.8 M 11.59,21.26 C 12.58,13.85 14.14,9.66 16.53,5.62 M 10.77,17.97 C 7.23,9.49 5.01,9.98 3.77,13.85 M 9.45,21.26 C 8.54,14.1 6.73,10.48 5.01,11.38 M 12.82,21.26 C 14.06,14.67 16.94,11.71 20.23,10.56 c -4.28,3.13 -5.84,6.91 -6.34,10.7 M 16.36,6.36 c -1.23,-2.3 1.48,-3.04 1.23,-0.66 c 1.23,-2.39 3.29,-2.3 1.81,-0.49 M 15.29,8.09 c -1.48,-2.22 0.91,-3.21 1.32,-0.66 c 1.73,-2.06 3.62,-1.07 1.23,0.33 M 14.39,9.82 c -1.48,-2.22 0.91,-3.29 1.32,-0.82 c 1.89,-1.73 3.54,-0.66 1.15,0.58 M 16.94,4.39 c -0.08,-1.97 1.89,-2.22 1.32,-0.41")) }),
    PlantMugwort(.85f,{ listOf(L("M 11.98,21.26 L 11.98,6.64 M 11.98,19.63 c -0.81,-3.25 -3.25,-3.82 -5.44,-3.65 c -2.03,0.16 -2.03,-0.97 -0.41,-1.3 c -4.06,-2.44 -3.41,-3.98 -0.16,-2.03 c -2.68,-3.65 -0.89,-4.63 1.22,-1.22 c 1.38,1.54 3.25,2.6 4.79,3.25 M 11.98,14.76 c -1.62,-3.25 -4.06,-2.6 -5.03,-4.22 c -0.97,-1.46 -0.24,-2.44 1.14,-1.14 c -2.27,-4.79 -0.24,-5.68 1.38,-1.54 c -0.32,-2.68 -0.49,-5.12 0.89,-5.12 s 1.14,2.44 1.62,3.9 c 1.46,-4.06 3.49,-2.27 1.3,1.22 c 3.41,-2.76 4.79,-0.97 1.71,1.46 c 3.09,-1.54 4.22,0.49 1.14,1.62 c -2.03,0.73 -3.25,2.44 -4.14,3.82 M 11.98,19.63 c 0.81,-3.09 3.65,-3.82 5.52,-3.73 c 2.19,0.08 2.27,-0.89 0.41,-1.38 c 4.06,-2.52 3.33,-4.3 0.16,-2.19 c 2.03,-3.65 0.16,-4.22 -1.62,-0.73 c -1.54,1.3 -2.92,2.11 -4.47,2.92")) }),
    PlantOlive(.85f,{ listOf(L("M 2.74,19.01 L 20.37,3.14 M 6.27,15.48 C 4.51,11.07 5.83,7.2 7.59,4.46 C 8.47,8.61 7.5,12.31 6.27,15.48 z M 10.68,11.96 c 3.53,-2.12 7.05,-2.56 10.58,-1.06 c -3.53,2.47 -7.05,2.47 -10.58,1.06 z M 8.91,13.72 c 2.12,-0.35 3,0.62 3.17,1.76 M 12.09,15.22 c -2.38,-0.62 -3.7,3.88 -1.23,5.29 c 3.44,1.85 4.41,-4.5 1.23,-5.29 z M 11.91,16.36 c -0.88,0.18 -1.15,0.79 -1.15,1.59")) }),
    PlantRagweed(.85f,{ listOf(L("M 12,21.26 L 12,12.99 M 12,5.55 a 1.4,1.4 0 0,0 0,-2.81 a 1.4,1.4 0 0,0 0,2.81 z M 12,9.27 a 1.4,1.4 0 1,0 0,-2.81 a 1.4,1.4 0 1,0 0,2.81 z M 12,12.99 a 1.4,1.4 0 1,0 0,-2.81 a 1.4,1.4 0 1,0 0,2.81 z M 12,21.26 c -1.65,-2.48 -2.48,-3.47 -4.38,-3.14 c -2.15,0.41 -2.64,-0.66 -0.41,-1.49 c -2.98,-1.24 -4.13,-3.88 -2.64,-3.55 l 3.14,2.15 c -0.91,-4.3 1.32,-3.55 1.9,0.25 L 10.35,19.6 M 12,21.26 c 1.65,-2.48 2.48,-3.47 4.38,-3.14 c 2.15,0.41 2.64,-0.66 0.41,-1.49 c 2.98,-1.24 4.13,-3.88 2.64,-3.55 l -3.14,2.15 c 0.91,-4.3 -1.32,-3.55 -1.9,0.25 L 13.65,19.6")) }),
    Wave(1f,{ listOf(L("M 2.88,14.49 c 3.65,0 4.56,-1.82 5.47,-4.56 c 0.91,-3.65 5.47,-5.47 8.21,-2.74 c -2.74,-0.91 -4.56,0.91 -3.65,2.74 c 0.91,2.74 4.56,3.65 8.21,3.65 M 2.88,18.14 c 1.82,0 2.74,-0.91 4.56,-0.91 s 2.74,0.91 4.56,0.91 s 2.74,-0.91 4.56,-0.91 s 2.74,0.91 4.56,0.91")) }),
    SeaPeriod(1f,{ listOf(L("M 2.87,12 A 9.13,9.13 0 1,0 21.13,12 A 9.13,9.13 0 1,0 2.87,12 ZM 12,12 L 12,6.52M 12,12 L 16.11,14.28")) }),
    // The sea temperature: a thermometer standing on a wave. The sea level: a wave with the arrow of the trend.
    SeaTemp(1f,{ listOf(L("M 10.6,3.3 a 1.4,1.4 0 0,1 2.8,0 l 0,8.4 a 2.9,2.9 0 1,1 -2.8,0 Z M 3,19.9 c 1.8,0 2.7,-0.9 4.5,-0.9 s 2.7,0.9 4.5,0.9 s 2.7,-0.9 4.5,-0.9 s 2.7,0.9 4.5,0.9")) }),
    SeaLevelDown(1f,{ listOf(L("M 3.88,16.79 C 9.68,9.82 14.32,23.75 20.12,16.79M 12,5.18 L 12,12.15M 8.52,8.66 L 12,12.15M 15.48,8.66 L 12,12.15")) }),
    SeaLevel(1f,{ listOf(L("M 3.88,16.79 C 9.68,9.82 14.32,23.75 20.12,16.79M 12,5.18 L 12,12.15M 8.52,8.66 L 12,5.18M 15.48,8.66 L 12,5.18")) }),
    SetBackground(1f,{ listOf(L("M 2.88,12 A 9.12,9.12 0 0,0 21.12,12 A 9.12,9.12 0 0,0 2.88,12 ZM 12,5.92 L 12,12M 12,12 L 17.07,15.04")) }),
    SetLanguage(1f,{ listOf(L("M 2.88,12 A 9.12,9.12 0 0,0 21.12,12 A 9.12,9.12 0 0,0 2.88,12 ZM 2.88,12 L 21.12,12M 12,2.88 L 12,21.12M 7.44,12 A 4.56,9.12 0 0,0 16.56,12 A 4.56,9.12 0 0,0 7.44,12 Z")) }),
    SetUnits(1f,{ listOf(L("M 3.09,6.06 L 20.91,6.06"),L("M 6.06,6.06 A 1.98,1.98 0 0,0 10.02,6.06 A 1.98,1.98 0 0,0 6.06,6.06 Z",fill=true),L("M 3.09,12 L 20.91,12"),L("M 13.98,12 A 1.98,1.98 0 0,0 17.94,12 A 1.98,1.98 0 0,0 13.98,12 Z",fill=true),L("M 3.09,17.94 L 20.91,17.94"),L("M 6.06,17.94 A 1.98,1.98 0 0,0 10.02,17.94 A 1.98,1.98 0 0,0 6.06,17.94 Z",fill=true)) }),
    SetOverview(1f,{ listOf(L("M 5.68,3.88 L 9.29,3.88 A 1.81,1.81 0 0,1 11.1,5.68 L 11.1,9.29 A 1.81,1.81 0 0,1 9.29,11.1 L 5.68,11.1 A 1.81,1.81 0 0,1 3.88,9.29 L 3.88,5.68 A 1.81,1.81 0 0,1 5.68,3.88 ZM 5.68,12.9 L 9.29,12.9 A 1.81,1.81 0 0,1 11.1,14.71 L 11.1,18.32 A 1.81,1.81 0 0,1 9.29,20.12 L 5.68,20.12 A 1.81,1.81 0 0,1 3.88,18.32 L 3.88,14.71 A 1.81,1.81 0 0,1 5.68,12.9 ZM 14.71,3.88 L 18.32,3.88 A 1.81,1.81 0 0,1 20.12,5.68 L 20.12,9.29 A 1.81,1.81 0 0,1 18.32,11.1 L 14.71,11.1 A 1.81,1.81 0 0,1 12.9,9.29 L 12.9,5.68 A 1.81,1.81 0 0,1 14.71,3.88 ZM 14.71,12.9 L 18.32,12.9 A 1.81,1.81 0 0,1 20.12,14.71 L 20.12,18.32 A 1.81,1.81 0 0,1 18.32,20.12 L 14.71,20.12 A 1.81,1.81 0 0,1 12.9,18.32 L 12.9,14.71 A 1.81,1.81 0 0,1 14.71,12.9 Z")) }),
    SetForecast(1f,{ listOf(L("M 4.57,12 C 9.75,11.14 14.07,8.54 20.12,5.09M 4.57,12 C 9.75,12.86 14.07,15.46 20.12,18.91M 4.57,12 L 20.12,12"),L("M 3.18,12 A 1.38,1.38 0 1,0 5.95,12 A 1.38,1.38 0 1,0 3.18,12 Z",fill=true)) }),
    SetQuake(1f,{ listOf(L(QuakeGlyphD)) }),
    QuakeTime(1f,{ listOf(L("M 3,12 A 9,9 0 1,0 21,12 A 9,9 0 1,0 3,12 Z"),L("M 12,7 L 12,12 L 15.5,14.5")) }),
    QuakePin(1f,{ listOf(L("M 12,21.5 C 9,17.5 5.5,14 5.5,9.5 A 6.5,6.5 0 0,1 18.5,9.5 C 18.5,14 15,17.5 12,21.5 Z"),L("M 9.6,9.5 A 2.4,2.4 0 1,0 14.4,9.5 A 2.4,2.4 0 1,0 9.6,9.5 Z")) }),
    QuakeRegion(1f,{ listOf(L("M 3,6 L 9,4 L 15,6 L 21,4 L 21,18 L 15,20 L 9,18 L 3,20 Z"),L("M 9,4 L 9,18 M 15,6 L 15,20",muted=true)) }),
    QuakeDistance(1f,{ listOf(L("M 3,12 L 21,12 M 6.5,8.5 L 3,12 L 6.5,15.5 M 17.5,8.5 L 21,12 L 17.5,15.5")) }),
    QuakeDepth(1f,{ listOf(L("M 12,3 L 12,16.5 M 7.5,12 L 12,16.5 L 16.5,12"),L("M 4,20.5 L 20,20.5")) }),
    QuakeFelt(1f,{ listOf(L("M 9.5,8 A 3,3 0 1,0 15.5,8 A 3,3 0 1,0 9.5,8 Z"),L("M 5.5,20 C 5.5,15.5 8.5,13 12.5,13 C 16.5,13 19.5,15.5 19.5,20")) }),
    // Direction of the Nearby events list: three bars getting shorter and an arrow down (descending) or up (ascending).
    Sort(1f,{ listOf(L("M 3,6 L 13,6 M 3,12 L 10.5,12 M 3,18 L 8,18"),L("M 17.5,4 L 17.5,20 M 14,16.5 L 17.5,20 L 21,16.5")) }),
    SortUp(1f,{ listOf(L("M 3,6 L 13,6 M 3,12 L 10.5,12 M 3,18 L 8,18"),L("M 17.5,20 L 17.5,4 M 14,7.5 L 17.5,4 L 21,7.5")) }),
    // Lightning of the Nearby events tab (portrait key shape) and fires (a later step).
    Bolt(1f,{ listOf(L(BoltGlyphD)) }),
    Fire(1f,{ listOf(L(FireGlyphD)) }),
    Volcano(1f,{ listOf(L(VolcanoGlyphD)) }),
    Flood(1f,{ listOf(L(FloodGlyphD)) }),
    Cyclone(1f,{ listOf(L(CycloneGlyphD,fill=true)) }),
    Disaster(1f,{ listOf(L(DisasterGlyphD,fill=true)) }),
    SetNotifications(1f,{ listOf(L("M 4.76,16.78 L 7.47,13.15 L 7.47,8.63 C 7.47,2.29 16.53,2.29 16.53,8.63 L 16.53,13.15 L 19.24,16.78 Z"),L("M 10.64,19.49 A 1.36,1.36 0 0,0 13.36,19.49 A 1.36,1.36 0 0,0 10.64,19.49 Z",fill=true)) }),
    SetWidgets(1f,{ listOf(L("M 5.68,3.88 L 18.32,3.88 A 1.81,1.81 0 0,1 20.12,5.68 L 20.12,8.39 A 1.81,1.81 0 0,1 18.32,10.19 L 5.68,10.19 A 1.81,1.81 0 0,1 3.88,8.39 L 3.88,5.68 A 1.81,1.81 0 0,1 5.68,3.88 ZM 5.68,12.9 L 9.29,12.9 A 1.81,1.81 0 0,1 11.1,14.71 L 11.1,18.32 A 1.81,1.81 0 0,1 9.29,20.12 L 5.68,20.12 A 1.81,1.81 0 0,1 3.88,18.32 L 3.88,14.71 A 1.81,1.81 0 0,1 5.68,12.9 ZM 14.71,12.9 L 18.32,12.9 A 1.81,1.81 0 0,1 20.12,14.71 L 20.12,18.32 A 1.81,1.81 0 0,1 18.32,20.12 L 14.71,20.12 A 1.81,1.81 0 0,1 12.9,18.32 L 12.9,14.71 A 1.81,1.81 0 0,1 14.71,12.9 Z")) }),
    SetAbout(1f,{ listOf(L("M 2.88,12 A 9.12,9.12 0 0,0 21.12,12 A 9.12,9.12 0 0,0 2.88,12 ZM 12,10.99 L 12,17.07"),L("M 10.99,7.44 A 1.01,1.01 0 0,0 13.01,7.44 A 1.01,1.01 0 0,0 10.99,7.44 Z",fill=true)) }),
    SetBackup(1f,{ listOf(L("M 4.78,14.71 L 4.78,20.12M 4.78,20.12 L 19.22,20.12M 19.22,20.12 L 19.22,14.71M 12,3.88 L 12,15.61M 7.49,11.1 L 12,15.61M 12,15.61 L 16.51,11.1")) }),
    ;
    val layers:List<GlyphLayer> by lazy { make() }
}

internal const val GlyphLine=1.75f
/** The thinnest line of an icon in dp: small icons of the widgets, the meteogram and the notifications. */
internal const val GlyphMinDp=1.0f

/** Draws a glyph over the whole draw area. dp: the size of the area in dp (for pictures drawn at density 1). */
internal fun DrawScope.drawGlyph(g:Glyph,color:Color,muted:Color=color,turn:Float=0f,dp:Float=size.width/density) {
    val k=size.width/24f
    val line=max(GlyphLine,GlyphMinDp*24f/dp.coerceAtLeast(1f))
    scale(k,k,Offset.Zero) { drawGlyphLayers(g,color,muted,turn,line) }
}

/** The layers of a glyph in its 24 grid; line: the line of a layer of weight 1 in units of the grid. */
internal fun DrawScope.drawGlyphLayers(g:Glyph,color:Color,muted:Color=color,turn:Float=0f,line:Float=GlyphLine) {
    for(l in g.layers) {
        val c=if(l.muted) muted else color
        if(l.turns && turn!=0f) rotate(turn,Offset(12f,12f)) { paint(l,c,line*g.line) } else paint(l,c,line*g.line)
    }
}
private fun DrawScope.paint(l:GlyphLayer,c:Color,line:Float) {
    if(l.fill) drawPath(l.path,c) else drawPath(l.path,c,style=Stroke(line*l.weight,cap=StrokeCap.Round,join=StrokeJoin.Round))
}

@Composable internal fun GlyphIcon(g:Glyph,color:Color,dimension:Dp,muted:Color=color,turn:Float=0f,modifier:Modifier=Modifier) {
    Canvas(modifier.size(dimension)) { drawGlyph(g,color,muted,turn) }
}

/** The glyph as a picture of px pixels for the widgets and the notifications; dp is the size it is shown at. */
internal fun glyphPicture(g:Glyph,color:Int,px:Int,dp:Float=18f,muted:Int=color,turn:Float=0f):Bitmap {
    val n=px.coerceAtLeast(1)
    val image=ImageBitmap(n,n)
    CanvasDrawScope().draw(Density(1f),LayoutDirection.Ltr,androidx.compose.ui.graphics.Canvas(image),Size(n.toFloat(),n.toFloat())) { drawGlyph(g,Color(color),Color(muted),turn,dp) }
    return image.asAndroidBitmap()
}
