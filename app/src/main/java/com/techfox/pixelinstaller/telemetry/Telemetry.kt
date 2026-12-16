package com.techfox.pixelinstaller.telemetry

typealias TelemetrySink = com.techfox.pixelinstaller.core.telemetry.TelemetrySink
typealias NoOpTelemetrySink = com.techfox.pixelinstaller.core.telemetry.NoOpTelemetrySink

object Telemetry {
    val isCollecting: Boolean get() = com.techfox.pixelinstaller.core.telemetry.Telemetry.isCollecting
    fun install(sink: TelemetrySink) = com.techfox.pixelinstaller.core.telemetry.Telemetry.install(sink)
    fun event(name: String, vararg params: Pair<String, Any?>) = com.techfox.pixelinstaller.core.telemetry.Telemetry.event(name, *params)
    fun event(name: String, params: Map<String, Any?>) = com.techfox.pixelinstaller.core.telemetry.Telemetry.event(name, params)
    fun feature(feature: String) = com.techfox.pixelinstaller.core.telemetry.Telemetry.feature(feature)
    fun setUserProperty(name: String, value: String?) = com.techfox.pixelinstaller.core.telemetry.Telemetry.setUserProperty(name, value)
    fun recordException(throwable: Throwable) = com.techfox.pixelinstaller.core.telemetry.Telemetry.recordException(throwable)
    fun breadcrumb(message: String) = com.techfox.pixelinstaller.core.telemetry.Telemetry.breadcrumb(message)
    fun setCollectionEnabled(enabled: Boolean) = com.techfox.pixelinstaller.core.telemetry.Telemetry.setCollectionEnabled(enabled)
}
