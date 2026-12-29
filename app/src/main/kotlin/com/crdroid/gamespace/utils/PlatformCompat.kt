/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.crdroid.gamespace.utils

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.ServiceManager
import android.os.SystemProperties
import android.os.UserHandle
import android.provider.Settings
import com.crdroid.gamespace.R

/**
 * Reflection-backed compatibility layer isolating optional LineageOS, LiveDisplay,
 * Health, and PowerShare APIs so GameSpace compiles and runs cleanly across
 * AxionOS, MistOS, crDroid, LineageOS, Evolution-X, and other AOSP custom ROMs.
 */
object PlatformCompat {

    const val SETTING_PULSE_BASS_HAPTICS = "pulse_bass_haptics"
    const val SETTING_DOUBLE_TAP_SLEEP = "double_tap_sleep_gesture"
    const val SETTING_HIGH_TOUCH_POLLING = "high_touch_polling_rate_enable"
    const val SETTING_BYPASS_CHARGE = "bypass_charge_enabled"
    const val SETTING_SYSTEM_PROFILES = "system_profiles_enabled"

    const val FAST_CHARGE_NONE: Int by lazy {
        readIntField("vendor.lineage.health.FastChargeMode", "NONE", 0)
    }
    const val FAST_CHARGE_ON: Int by lazy {
        readIntField("vendor.lineage.health.FastChargeMode", "FAST_CHARGE", 1)
    }

    private val lineageSettingsClass: Class<*>? by lazy { loadClass("lineageos.providers.LineageSettings\$System") }
    private val lineageHardwareClass: Class<*>? by lazy { loadClass("lineageos.hardware.LineageHardwareManager") }
    private val liveDisplayClass: Class<*>? by lazy { loadClass("lineageos.hardware.LiveDisplayManager") }
    private val healthClass: Class<*>? by lazy { loadClass("lineageos.health.HealthInterface") }
    private val powerShareClass: Class<*>? by lazy { loadClass("vendor.lineage.powershare.IPowerShare") }
    private val powerShareStubClass: Class<*>? by lazy { loadClass("vendor.lineage.powershare.IPowerShare\$Stub") }

    private val featureHighTouchPolling: Int by lazy {
        readIntField("lineageos.hardware.LineageHardwareManager", "FEATURE_HIGH_TOUCH_POLLING_RATE", -1)
    }
    private val featureReadingEnhancement: Int by lazy {
        readIntField("lineageos.hardware.LineageHardwareManager", "FEATURE_READING_ENHANCEMENT", -1)
    }
    private val modeOutdoor: Int by lazy {
        readIntField("lineageos.hardware.LiveDisplayManager", "MODE_OUTDOOR", -1)
    }

    interface PowerShareHandle {
        fun isEnabled(): Boolean
        fun setEnabled(enabled: Boolean)
    }

    fun hasLineageSettings(): Boolean = lineageSettingsClass != null

    fun isProfilesSupported(context: Context): Boolean =
        readBoolConfig(context, R.bool.config_supports_profiles)

    fun isSmartPixelsSupported(context: Context): Boolean =
        readBoolConfig(context, R.bool.config_supports_smart_pixels)

    fun isDoubleTapSleepSupported(context: Context): Boolean =
        readBoolConfig(context, R.bool.config_supports_double_tap_sleep) || hasLineageSettings()

    fun isPulseBassHapticsSupported(context: Context, hasVibrator: Boolean): Boolean =
        hasVibrator && readBoolConfig(context, R.bool.config_supports_pulse_bass_haptics)

    fun isBypassChargeSupported(context: Context): Boolean =
        readBoolConfig(context, R.bool.config_supports_bypass_charge) ||
            Build.MANUFACTURER.equals("Google", ignoreCase = true) ||
            SystemProperties.getBoolean("persist.sys.battery_bypass_supported", false)

    fun isHighTouchPollingSupported(context: Context): Boolean =
        isHardwareFeatureSupported(context, featureHighTouchPolling)

    fun isReadingEnhancementSupported(context: Context): Boolean =
        isHardwareFeatureSupported(context, featureReadingEnhancement)

    fun getReadingEnhancement(context: Context): Boolean = runCatching {
        val hw = getHardwareInstance(context) ?: return false
        if (featureReadingEnhancement < 0) return false
        hw.javaClass.getMethod("get", Int::class.javaPrimitiveType)
            .invoke(hw, featureReadingEnhancement) as? Boolean ?: false
    }.getOrDefault(false)

    fun setReadingEnhancement(context: Context, enabled: Boolean) {
        runCatching {
            val hw = getHardwareInstance(context) ?: return
            if (featureReadingEnhancement < 0) return
            hw.javaClass.getMethod("set", Int::class.javaPrimitiveType, Boolean::class.javaPrimitiveType)
                .invoke(hw, featureReadingEnhancement, enabled)
        }
    }

    fun isOutdoorModeSupported(context: Context): Boolean = runCatching {
        val ld = getLiveDisplayInstance(context) ?: return false
        if (modeOutdoor < 0) return false
        val config = ld.javaClass.getMethod("getConfig").invoke(ld) ?: return false
        config.javaClass.getMethod("hasFeature", Int::class.javaPrimitiveType)
            .invoke(config, modeOutdoor) as? Boolean ?: false
    }.getOrDefault(false)

    fun getAutoOutdoorMode(context: Context): Boolean = runCatching {
        val ld = getLiveDisplayInstance(context) ?: return false
        ld.javaClass.getMethod("isAutomaticOutdoorModeEnabled").invoke(ld) as? Boolean ?: false
    }.getOrDefault(false)

    fun setAutoOutdoorMode(context: Context, enabled: Boolean) {
        runCatching {
            val ld = getLiveDisplayInstance(context) ?: return
            ld.javaClass.getMethod("setAutomaticOutdoorModeEnabled", Boolean::class.javaPrimitiveType)
                .invoke(ld, enabled)
        }
    }

    fun isFastChargeSupported(context: Context): Boolean = runCatching {
        val h = getHealthInstance(context) ?: return false
        h.javaClass.getMethod("isFastChargeSupported").invoke(h) as? Boolean ?: false
    }.getOrDefault(false)

    fun getFastChargeMode(context: Context): Int = runCatching {
        val h = getHealthInstance(context) ?: return FAST_CHARGE_NONE
        val mode = h.javaClass.getMethod("getFastChargeMode").invoke(h) as? Int ?: 0
        if (mode != 0) mode else FAST_CHARGE_NONE
    }.getOrDefault(FAST_CHARGE_NONE)

    fun setFastChargeMode(context: Context, mode: Int) {
        runCatching {
            val h = getHealthInstance(context) ?: return
            h.javaClass.getMethod("setFastChargeMode", Int::class.javaPrimitiveType)
                .invoke(h, mode)
        }
    }

    fun getPowerShareHandle(): PowerShareHandle? = runCatching {
        val iface = powerShareClass ?: return null
        val stub = powerShareStubClass ?: return null
        val descriptor = iface.getField("DESCRIPTOR").get(null) as? String ?: return null
        val binder = ServiceManager.getService("$descriptor/default") ?: return null
        val hal = stub.getMethod("asInterface", IBinder::class.java).invoke(null, binder) ?: return null
        val isEnabledMethod = hal.javaClass.getMethod("isEnabled")
        val setEnabledMethod = hal.javaClass.getMethod("setEnabled", Boolean::class.javaPrimitiveType)
        // Probe once to ensure the HAL responds (matches SystemUI's PowerShare tile check)
        isEnabledMethod.invoke(hal)
        object : PowerShareHandle {
            override fun isEnabled(): Boolean = runCatching {
                isEnabledMethod.invoke(hal) as? Boolean ?: false
            }.getOrDefault(false)

            override fun setEnabled(enabled: Boolean) {
                runCatching { setEnabledMethod.invoke(hal, enabled) }
            }
        }
    }.getOrNull()

    fun getLineageSystemInt(resolver: ContentResolver, key: String, default: Int): Int {
        val cls = lineageSettingsClass
        if (cls != null) {
            val value = runCatching {
                cls.getMethod(
                    "getIntForUser",
                    ContentResolver::class.java,
                    String::class.java,
                    Int::class.javaPrimitiveType,
                    Int::class.javaPrimitiveType,
                ).invoke(null, resolver, key, default, UserHandle.USER_CURRENT) as? Int
            }.getOrNull()
            if (value != null) return value
        }
        return Settings.System.getIntForUser(resolver, key, default, UserHandle.USER_CURRENT)
    }

    fun putLineageSystemInt(resolver: ContentResolver, key: String, value: Int) {
        val cls = lineageSettingsClass
        if (cls != null) {
            val ok = runCatching {
                cls.getMethod(
                    "putIntForUser",
                    ContentResolver::class.java,
                    String::class.java,
                    Int::class.javaPrimitiveType,
                    Int::class.javaPrimitiveType,
                ).invoke(null, resolver, key, value, UserHandle.USER_CURRENT)
            }.isSuccess
            if (ok) return
        }
        runCatching {
            Settings.System.putIntForUser(resolver, key, value, UserHandle.USER_CURRENT)
        }
    }

    fun getLineageSystemUri(key: String): Uri {
        val cls = lineageSettingsClass
        if (cls != null) {
            val uri = runCatching {
                cls.getMethod("getUriFor", String::class.java).invoke(null, key) as? Uri
            }.getOrNull()
            if (uri != null) return uri
        }
        return Settings.System.getUriFor(key)
    }

    private fun getHardwareInstance(context: Context): Any? = runCatching {
        lineageHardwareClass?.getMethod("getInstance", Context::class.java)?.invoke(null, context)
    }.getOrNull()

    private fun isHardwareFeatureSupported(context: Context, feature: Int): Boolean = runCatching {
        if (feature < 0) return false
        val hw = getHardwareInstance(context) ?: return false
        hw.javaClass.getMethod("isSupported", Int::class.javaPrimitiveType)
            .invoke(hw, feature) as? Boolean ?: false
    }.getOrDefault(false)

    private fun getLiveDisplayInstance(context: Context): Any? = runCatching {
        liveDisplayClass?.getMethod("getInstance", Context::class.java)?.invoke(null, context)
    }.getOrNull()

    private fun getHealthInstance(context: Context): Any? = runCatching {
        healthClass?.getMethod("getInstance", Context::class.java)?.invoke(null, context)
    }.getOrNull()

    private fun readBoolConfig(context: Context, resId: Int): Boolean =
        runCatching { context.resources.getBoolean(resId) }.getOrDefault(false)

    private fun readIntField(className: String, fieldName: String, default: Int): Int = try {
        Class.forName(className).getField(fieldName).getInt(null)
    } catch (_: Throwable) {
        default
    }

    private fun loadClass(name: String): Class<*>? = try {
        Class.forName(name)
    } catch (_: Throwable) {
        null
    }
}
