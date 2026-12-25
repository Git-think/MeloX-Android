package com.lladlam.melox.ui.glass

/**
 * 页面内 Glasmio 控件的开关。
 *
 * ⚠ 这批组件（开关 / 输入框 / 弹层）都必须**真机逐个验证**后再打开：
 *   它们是页面内的玻璃面，和弹窗走的不是同一条路径（弹窗是独立窗口 + 跨窗口采样，
 *   页面内控件读的是 `LocalGlassBackdrop` / `LocalBlurBackdrop` + material context）。
 *   历史上一次性全开导致过点击即闪退（日志里没有 Java 栈，属于渲染阶段崩溃），
 *   所以这里保留开关，出问题时能一秒钟定位到是哪一个。
 *
 * 打开方式：改成 `true` → 重新构建 → 真机点一遍对应控件。
 */
object MeloXGlasmioComponents {
    /**
     * 设置页开关（`MeloXGlassToggle` → `GlasmioSwitch`）。
     *
     * ⚠ 真机两次实测都会在**拨动开关的瞬间闪退**（日志里没有 Java 栈，属渲染阶段崩溃）：
     *   ① 只提供 `LocalGlassBackdrop` / `LocalBlurBackdrop` + material context —— 崩；
     *   ② 再把页面图层换成 `rememberCrossWindowBackdrop` 摊平副本（避免同帧写读同一
     *      RenderNode）—— 仍然崩。
     *   结论：`GlasmioSwitch` 与我们这种「整页录制 + 页面内玻璃控件」的宿主不兼容，
     *   保持本文件的手写开关实现。不要再打开这一项，除非 Glasmio 上游改了实现。
     */
    const val switchEnabled = false

    /** 输入框（`MeloXGlassTextField` → `GlasmioTextField`）。 */
    const val textFieldEnabled = true

    /**
     * 消息页气泡（`MessageBubble` → `GlasmioMessageBubble`）。
     *
     * ✅ 这一项是安全的：`GlasmioMessageBubble` 不读 `LocalGlassBackdrop` /
     *    `LocalBlurBackdrop`（字节码里两个引用都是 0），只是一块带尾巴的形状 + 颜色，
     *    不采样页面，所以不会踩到开关那条渲染崩溃路径。
     */
    const val messageBubbleEnabled = true

    /** 弹层（`MeloXGlassSheet` → `GlasmioBottomSheet`）。 */
    const val sheetEnabled = false
}
