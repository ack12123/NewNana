package com.tutupai.newnana

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.window.ComposeViewport
import com.tutupai.newnana.theme.LocalAppFontFamily
import com.tutupai.newnana.theme.WebFontWarmup
import com.tutupai.newnana.util.AppLog
import com.tutupai.newnana.util.AppLogTag
import com.tutupai.newnana.webfont.MISANS_CSS_URL
import com.tutupai.newnana.webfont.fetchBytesOrNull
import com.tutupai.newnana.webfont.installMiSansWebFonts
import com.tutupai.newnana.webfont.isConstrainedNetwork
import kotlinx.browser.window
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/** 首屏可见文字：解析完 MiSans CSS 后立即并行拉取对应分片，消除等首帧挂载后的串行瀑布等待。 */
private const val FIRST_SCREEN_PREFETCH_TEXT =
    "首页设置随机听一句人物娜娜开心姐三梦快手抖音主页直播间带刺玫瑰徐老太太钱于姐"

/** 覆盖设置、主题、关于、致谢、许可、搜索与播放器等常用二级界面字形，首屏就绪后后台预热避免切页跳字。 */
private const val CORE_UI_PREFETCH_TEXT =
    "设置外观主题颜色模式浅色深色跟随系统取色莫奈配色风格色彩规格平滑圆角连续曲率" +
        "液态玻璃背景模糊渐进强度轻柔标准强烈极致不透明度清透通透均衡描边悬浮播放条" +
        "搜索音频模糊匹配拼音全拼首字母跳字未找到结果建议清空输入导入本地暂不支持安卓" +
        "关于版本开源许可第三方组件致谢源码仓库字体项目链接协议版权声明隐私说明返回" +
        "展开收起播放暂停停止正在加载内置离线可播全部曲库娜娜开心姐三梦带刺玫瑰徐老太太钱于姐"

private const val PREWARM_IDLE_DELAY_MS = 350L

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    AppLog.i(AppLogTag.APP) {
        "Web 入口启动 channel=${AppLog.channelLabel} platform=${AppLog.platformName} " +
            "host=${window.location.host} path=${window.location.pathname}"
    }
    // 字体默认使用 Xiaomi HyperOS 官方 MiSans 可变字体（按需加载官方 CSS 分片，不修改或本地子集化）；
    // 官方 CDN 不可用或弱网超时时再按需回退到随包 Noto Sans SC 子集，正常访问不提前浪费 1 MiB 带宽。
    ComposeViewport(
        configure = {
            isA11YEnabled = true
            enableBrowserWindowInsets = true
            fontFallbackUrl = webFontFallbackUrl(window.location.hostname)
        },
    ) {
        val fontFamilyResolver = LocalFontFamilyResolver.current
        val scope = rememberCoroutineScope()
        val useBundledFont = remember { preferBundledWebFont(window.location.hostname) }
        val miSansManager =
            remember(fontFamilyResolver, useBundledFont) {
                if (useBundledFont) null else installMiSansWebFonts(MISANS_CSS_URL, fontFamilyResolver, scope)
            }
        DisposableEffect(miSansManager) {
            onDispose { miSansManager?.close() }
        }
        var webFontFamily by remember { mutableStateOf<FontFamily?>(null) }
        var fontSourceIsMiSans by remember { mutableStateOf(false) }
        var fontLoadFailed by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) {
            val miSans =
                if (miSansManager == null) {
                    null
                } else {
                    try {
                        miSansManager.loadBaseFamily(initialText = FIRST_SCREEN_PREFETCH_TEXT)
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Throwable) {
                        AppLog.w("App", "MiSans Web 字体加载异常，尝试回退字体", error)
                        null
                    }
                }
            if (miSans != null) {
                AppLog.i(AppLogTag.APP) { "Web 字体基础子集就绪（MiSans），等待首屏中文分片" }
                fontSourceIsMiSans = true
                webFontFamily = miSans
            } else {
                if (miSansManager != null) {
                    AppLog.w("App", "MiSans Web 字体不可用，回退 Noto Sans SC 子集", null)
                    miSansManager.close()
                }
                val fallback = loadWebFontFamily()
                if (fallback == null) {
                    AppLog.i(AppLogTag.APP) { "Web 字体加载失败，保持启动页并提示重试" }
                    fontLoadFailed = true
                } else {
                    val source = if (miSansManager == null) "随包 Noto Sans SC 子集" else "Noto Sans SC 回退子集"
                    AppLog.i(AppLogTag.APP) { "Web 字体加载完成（$source）" }
                    fontSourceIsMiSans = false
                    webFontFamily = fallback
                }
            }
        }
        val family = webFontFamily
        if (fontLoadFailed) {
            LaunchedEffect(Unit) {
                AppLog.i(AppLogTag.APP) { "通知启动页字体加载失败" }
                newnanaNotifyFailure("字体加载失败，请检查网络后重新载入。")
            }
        } else if (family != null) {
            LaunchedEffect(family, fontSourceIsMiSans) {
                // 等首帧可见文字触发的 MiSans 中文分片全部安装完成再退出启动页；
                // 若弱网下 MiSans 分片超时或失败，按需加载随包 Noto 回退字体，避免露出缺字方块。
                withFrameNanos { }
                if (fontSourceIsMiSans && miSansManager != null) {
                    val settled = miSansManager.awaitSettled()
                    if (!settled) {
                        AppLog.w("App", "MiSans 分片加载超时或不全，按需回退随包 Noto Sans SC 子集", null)
                        val fallback = loadWebFontFamily()
                        if (fallback != null) {
                            miSansManager.close()
                            fontSourceIsMiSans = false
                            webFontFamily = fallback
                            return@LaunchedEffect
                        }
                    }
                }
                withFrameNanos { }
                AppLog.i(AppLogTag.APP) { "首帧渲染完成，启动页退场" }
                newnanaNotifyReady()
                if (fontSourceIsMiSans && miSansManager != null && !isConstrainedNetwork()) {
                    delay(PREWARM_IDLE_DELAY_MS)
                    miSansManager.prefetchText(CORE_UI_PREFETCH_TEXT)
                }
            }
            CompositionLocalProvider(LocalAppFontFamily provides family) {
                App()
                WebFontWarmup(enabled = !useBundledFont)
            }
        }
    }
}

/**
 * 生僻字/emoji 的远程回退字体走同源 `/font-fallback/` 代理，该代理由 Cloudflare Worker（`worker/index.js`）提供；
 * GitHub Pages 等纯静态托管没有它，置空以免每次回退都产生 404 请求（常规字符仍由随包 Noto 子集覆盖）。
 */
internal fun webFontFallbackUrl(
    hostname: String,
    origin: String = window.location.origin,
): String? =
    if (preferBundledWebFont(hostname)) {
        null
    } else {
        "$origin/font-fallback/"
    }

/**
 * GitHub Pages 等没有字体回退代理的纯静态托管：直接用随包的 Noto Sans SC 子集作为应用字体，
 * 不走 MiSans 官方 CDN 分片（iOS Safari 上远程分片加载不全时画布文字会缺字，且无代理可回退）。
 */
internal fun preferBundledWebFont(hostname: String): Boolean = hostname.lowercase().endsWith(".github.io")

/** 回退用 Noto Sans SC 可变字体：wght 轴 100–900，映射 Regular / Medium / SemiBold / Bold 四档。 */
private val WebFontWeightAxis =
    listOf(
        FontWeight.Normal to 400,
        FontWeight.Medium to 500,
        FontWeight.SemiBold to 600,
        FontWeight.Bold to 700,
    )

private const val NOTO_FONT_RESOURCE_PATH =
    "composeResources/com.tutupai.newnana.web.resources/font/noto_sans_sc_vf.woff2"

@OptIn(ExperimentalWasmJsInterop::class)
@JsFun("function newnanaResolveAssetUrl(path) { return new URL(path, document.baseURI).href; }")
private external fun resolveAssetUrl(path: String): String

/** 按页面实际部署路径（根路径或 GitHub Pages 子路径）解析随包资源，避免子路径站点请求源站根目录 404。 */
private suspend fun loadWebFontFamily(): FontFamily? {
    val bytes = fetchBytesOrNull(resolveAssetUrl(NOTO_FONT_RESOURCE_PATH)) ?: return null
    return FontFamily(
        WebFontWeightAxis.map { (weight, wght) ->
            Font(
                identity = "noto_sans_sc_vf_$wght",
                data = bytes,
                weight = weight,
                style = FontStyle.Normal,
                variationSettings = FontVariation.Settings(FontVariation.weight(wght)),
            )
        },
    )
}

@OptIn(ExperimentalWasmJsInterop::class)
@JsFun("function newnanaNotifyReady() { if (typeof window.newnanaAppReady === 'function') window.newnanaAppReady(); }")
private external fun newnanaNotifyReady()

@OptIn(ExperimentalWasmJsInterop::class)
@JsFun(
    "function newnanaNotifyFailure(message) { if (typeof window.newnanaAppFailed === 'function') window.newnanaAppFailed(message); }",
)
private external fun newnanaNotifyFailure(message: String)
