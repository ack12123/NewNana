// 自动生成（tools/generate-robolectric-r-stubs.py）——请勿手改；依赖变化后重跑脚本。
// Amper 不为 AAR 依赖生成 library R 类（AGP 会），Robolectric 沙箱加载 library
// 字节码里的 R.<type>.* 引用会 ClassNotFound。view tag 等仅比较 ID 的条目
// 从 0x7f000001 全局递增；需要 Resources 解析的条目显式别名到框架资源。

package androidx.customview.poolingcontainer

class R {
    object id {
        const val is_pooling_container_tag = 0x7f0001ab
        const val pooling_container_listener_holder_tag = 0x7f0001ac
    }
}
