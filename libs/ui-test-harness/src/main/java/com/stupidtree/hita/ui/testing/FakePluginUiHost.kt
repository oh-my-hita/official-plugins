package com.stupidtree.hita.ui.testing

import android.os.Bundle
import com.stupidtree.hita.api.PluginUiHost
import com.stupidtree.hita.api.ServiceKey
import com.stupidtree.hita.api.ThemeController
import com.stupidtree.hita.api.ThemeTokens

/**
 * 离线测试用轻量级 [PluginUiHost] 替身。
 *
 * 支持按 [ServiceKey] 注册/注销任意宿主或 T1 核心服务，记录服务查询与 [close] 调用轨迹，
 * 便于在无真机/无模拟器环境下覆盖「服务缺失」「未登录」「错误降级」与「正常渲染」等分支。
 */
class FakePluginUiHost(
    arguments: Bundle? = null,
    private val onClose: (() -> Unit)? = null,
) : PluginUiHost {

    private val servicesByName = LinkedHashMap<String, Any>()
    private val _requestedServiceKeys = mutableListOf<String>()
    private val lazyArguments = lazy(LazyThreadSafetyMode.NONE) { arguments ?: Bundle() }

    /** 已触发过的 [close] 调用次数。 */
    var closeCount: Int = 0
        private set

    /** 是否已调用过 [close]。 */
    val isClosed: Boolean
        get() = closeCount > 0

    /** 按顺序记录的 `host.service(...)` 查询过的服务名。 */
    val requestedServiceKeys: List<String>
        get() = _requestedServiceKeys.toList()

    override val arguments: Bundle
        get() = lazyArguments.value

    /** 注册一个服务实例；重复注册同一 [ServiceKey] 会覆盖旧实例。 */
    fun <T : Any> registerService(key: ServiceKey<T>, instance: T): FakePluginUiHost = apply {
        servicesByName[key.name] = instance
    }

    /** 移除已注册的服务，用于模拟对应插件未安装或服务不可用场景。 */
    fun <T : Any> unregisterService(key: ServiceKey<T>): FakePluginUiHost = apply {
        servicesByName.remove(key.name)
    }

    /** 清空全部已注册服务。 */
    fun clearServices(): FakePluginUiHost = apply {
        servicesByName.clear()
    }

    /** 仅重置交互计数与查询日志，保留已注册服务。 */
    fun resetInteractions(): FakePluginUiHost = apply {
        closeCount = 0
        _requestedServiceKeys.clear()
    }

    @Suppress("UNCHECKED_CAST")
    override fun <T : Any> service(key: ServiceKey<T>): T? {
        _requestedServiceKeys += key.name
        return servicesByName[key.name] as? T
    }

    override fun close() {
        closeCount += 1
        onClose?.invoke()
    }

    companion object {
        /** 创建一个不提供任何服务的空宿主，用于验证服务缺失降级态。 */
        fun empty(
            arguments: Bundle? = null,
            onClose: (() -> Unit)? = null,
        ): FakePluginUiHost = FakePluginUiHost(arguments = arguments, onClose = onClose)

        /** 使用 DSL 配置并创建 [FakePluginUiHost]。 */
        fun create(
            arguments: Bundle? = null,
            onClose: (() -> Unit)? = null,
            configure: FakePluginUiHost.() -> Unit,
        ): FakePluginUiHost = FakePluginUiHost(arguments = arguments, onClose = onClose).apply(configure)
    }
}

/**
 * 离线测试用轻量级 [ThemeController] 替身，供 `ui-next-*` 或读取宿主主题令牌的插件使用。
 */
class FakeThemeController(
    initialNightMode: Boolean = false,
    initialColorPreset: String = "CLASSIC",
    initialThemeStyle: String = "material",
    initialFontScale: Float = 1.0f,
    private var currentTokens: ThemeTokens = ThemeTokens(
        cornerRadiusDp = 20f,
        spacingDp = 16f,
        glassAlpha = 1.0f,
    ),
) : ThemeController {

    var nightMode: Boolean = initialNightMode
        private set

    private var currentColorPreset: String = initialColorPreset
    private var currentThemeStyle: String = initialThemeStyle
    private var currentFontScale: Float = initialFontScale

    val nightModeChanges: MutableList<Boolean> = mutableListOf()
    val colorPresetChanges: MutableList<String> = mutableListOf()
    val themeStyleChanges: MutableList<String> = mutableListOf()
    val fontScaleChanges: MutableList<Float> = mutableListOf()

    override fun setNightMode(night: Boolean) {
        nightMode = night
        nightModeChanges += night
    }

    override fun setColorPreset(preset: String): Boolean {
        currentColorPreset = preset
        colorPresetChanges += preset
        return true
    }

    override fun colorPreset(): String = currentColorPreset

    override fun setThemeStyle(style: String): Boolean {
        currentThemeStyle = style
        themeStyleChanges += style
        return true
    }

    override fun themeStyle(): String = currentThemeStyle

    override fun setFontScale(scale: Float): Boolean {
        currentFontScale = scale
        fontScaleChanges += scale
        return true
    }

    override fun fontScale(): Float = currentFontScale

    override fun tokens(): ThemeTokens = currentTokens

    fun updateTokens(tokens: ThemeTokens) {
        currentTokens = tokens
    }
}
