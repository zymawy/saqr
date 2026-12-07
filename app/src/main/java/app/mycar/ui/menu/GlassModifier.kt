package app.mycar.ui.menu

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.util.Log
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp

/**
 * A blurred, reduced picture of what was on screen when the cluster opened, for the glass buttons to
 * refract. [screenWidth] is the width in pixels of the screen it was taken from.
 */
@Stable
class GlassBackdrop(val frame: Bitmap, val screenWidth: Int) {
    internal val shader = BitmapShader(frame, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { filterMode = BitmapShader.FILTER_MODE_LINEAR }
}

/**
 * One glass button. With a picture of the screen it bends and tints that picture like a lens: more
 * at the rim, with a little colour fringing there. Without one it is a frosted pane. Either way it
 * has a bright rim, a highlight at the top and a soft shadow inside the bottom edge. Colours are
 * premultiplied. Everything is float inside and cast once at the end, so no built-in is asked to mix
 * precisions. Kept short: it runs for every pixel of every button, every frame of the animation.
 */
private const val GLASS_SHADER = """
uniform shader backdrop;
uniform float2 size;
uniform float2 origin;
uniform float scale;
uniform float hasFrame;
uniform float tint;
uniform float rim;

half4 main(float2 p) {
    float2 c = size * 0.5;
    float2 d = p - c;
    float r = length(d) / c.x;
    if (r > 1.0) { return half4(0.0); }
    float2 dir = d / max(length(d), 0.001);
    float up = -d.y / c.y;
    float3 col;
    float alpha = 1.0;
    if (hasFrame > 0.5) {
        float bend = r * r * r * 0.34;
        float2 uv = (origin + p - d * bend) * scale;
        float fringe = r * r * r * r * 3.0 * scale;
        col.r = backdrop.eval(uv + dir * fringe).r;
        col.g = backdrop.eval(uv).g;
        col.b = backdrop.eval(uv - dir * fringe).b;
    } else {
        float2 cell = floor((origin + p) * 0.5);
        float grain = fract(sin(dot(cell, float2(12.9898, 78.233))) * 43758.5453) - 0.5;
        col = float3(0.74 + 0.10 * up + grain * 0.035);
        alpha = 0.5;
    }
    col = mix(col, float3(1.0), tint);
    float edge = smoothstep(0.55, 1.0, r);
    col += edge * smoothstep(0.1, 0.95, up) * 0.34;
    col *= 1.0 - smoothstep(0.72, 1.0, r) * smoothstep(0.1, 0.95, -up) * 0.26;
    col = mix(col, float3(1.0), smoothstep(1.0 - rim * 2.0, 1.0 - rim, r) * 0.62);
    alpha *= 1.0 - smoothstep(1.0 - rim * 0.5, 1.0, r);
    return half4(half3(clamp(col, 0.0, 1.0) * alpha), half(alpha));
}
"""

private const val TAG = "SaqrGlass"

/** Null where the device or a test environment cannot compile the shader; the button then gets a plain fill. */
private fun glassShader(): RuntimeShader? = try {
    RuntimeShader(GLASS_SHADER)
} catch (problem: Throwable) {
    // Said once in the log, so a build that quietly falls back to the plain fill can be told apart on the car.
    Log.w(TAG, "Glass shader unavailable, using the plain fill", problem)
    null
}

/**
 * Draws a round glass button behind the content. [backdrop] is the screen picture, or null for the
 * frosted look. [tint] is how much white is mixed in.
 */
fun Modifier.liquidGlass(backdrop: GlassBackdrop?, tint: Float): Modifier = composed {
    val shader = remember { glassShader() }
    var origin by remember { mutableStateOf(Offset.Zero) }
    onGloballyPositioned { origin = it.positionInRoot() }.drawBehind {
        when (Glass.mode(hasFrame = backdrop != null, shaderWorks = shader != null)) {
            GlassMode.FLAT -> drawCircle(Color.White.copy(alpha = 0.22f + tint))
            else -> {
                checkNotNull(shader)
                shader.setFloatUniform("size", size.width, size.height)
                shader.setFloatUniform("origin", origin.x, origin.y)
                shader.setFloatUniform("tint", tint)
                shader.setFloatUniform("rim", 1.dp.toPx() / (size.width / 2))
                if (backdrop != null) {
                    shader.setInputShader("backdrop", backdrop.shader)
                    shader.setFloatUniform("scale", backdrop.frame.width.toFloat() / backdrop.screenWidth)
                    shader.setFloatUniform("hasFrame", 1f)
                } else {
                    shader.setInputShader("backdrop", EMPTY)
                    shader.setFloatUniform("scale", 1f)
                    shader.setFloatUniform("hasFrame", 0f)
                }
                drawCircle(ShaderBrush(shader))
            }
        }
    }
}

/** Stands in for the screen picture when there is none: the shader needs something bound. */
private val EMPTY: Shader by lazy {
    BitmapShader(Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888), Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
}
