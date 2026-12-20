package com.alekseevich47.notes.data.secure

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.alekseevich47.notes.data.download.ModelKind
import com.alekseevich47.notes.log.AppLog
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SecureSettingsStore @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val appContext = context.applicationContext
    private val prefs: SharedPreferences = openSecurePrefs(context)
    private val recognizerWrite = Any()
    private val _pinHash = MutableStateFlow(prefs.getString(KEY_PIN, null))
    private val _modelEnabled = MutableStateFlow(readModelFlags())
    private val _warmupOnBoot = MutableStateFlow(prefs.getBoolean(NotesPrefs.WARMUP_ON_BOOT, false))
    private val _recognizer = MutableStateFlow(
        NotesPrefs.stackOf(prefs.getString(NotesPrefs.RECOGNIZER, null)),
    )
    private val _hasDeepSeekKey = MutableStateFlow(!prefs.getString(KEY_DEEPSEEK, null).isNullOrBlank())
    private val _aiConsent = MutableStateFlow(prefs.getBoolean(KEY_AI_CONSENT, false))

    val pinHash: StateFlow<String?> = _pinHash.asStateFlow()
    val warmupOnBoot: StateFlow<Boolean> = _warmupOnBoot.asStateFlow()
    val recognizer: StateFlow<String> = _recognizer.asStateFlow()
    val hasDeepSeekKey: StateFlow<Boolean> = _hasDeepSeekKey.asStateFlow()
    val aiConsent: StateFlow<Boolean> = _aiConsent.asStateFlow()

    fun deepSeekKey(): String? = prefs.getString(KEY_DEEPSEEK, null)?.trim()?.takeIf { it.isNotEmpty() }

    fun setDeepSeekKey(value: String?) {
        val stored = value?.trim()?.takeIf { it.isNotEmpty() }
        prefs.edit().putString(KEY_DEEPSEEK, stored).commit()
        _hasDeepSeekKey.value = stored != null
        AppLog.i("Settings", if (stored == null) "deepseek key cleared" else "deepseek key saved")
    }

    fun setAiConsent(accepted: Boolean) {
        prefs.edit().putBoolean(KEY_AI_CONSENT, accepted).commit()
        _aiConsent.value = accepted
        AppLog.i("Settings", if (accepted) "ai consent on" else "ai consent off")
    }

    init {
        migrateStack()
    }

    /** Explicit switches only. A missing entry means the installed model is on. */
    val modelEnabled: StateFlow<Map<ModelKind, Boolean>> = _modelEnabled.asStateFlow()

    val hasPin: Boolean get() = !_pinHash.value.isNullOrBlank()

    fun isModelEnabled(kind: ModelKind): Boolean = _modelEnabled.value[kind] ?: true

    fun setModelEnabled(kind: ModelKind, enabled: Boolean) {
        prefs.edit().putBoolean(modelKey(kind), enabled).apply()
        _modelEnabled.value = _modelEnabled.value + (kind to enabled)
    }

    fun clearModelEnabled(kind: ModelKind) {
        prefs.edit().remove(modelKey(kind)).apply()
        _modelEnabled.value = _modelEnabled.value - kind
    }

    fun setPinHash(hash: String?) {
        prefs.edit().putString(KEY_PIN, hash).apply()
        _pinHash.value = hash
    }

    /**
     * Failures, the elapsed-realtime deadline, and the boot id they belong to.
     * A failed read of `/proc/sys/kernel/random/boot_id` is ignored, so a wall-clock
     * change on the same boot cannot drop the lock.
     */
    fun loadPinThrottle(nowElapsed: Long): PinThrottleState {
        val stored = PinThrottleState(
            failures = prefs.getInt(KEY_PIN_FAILURES, 0).coerceAtLeast(0),
            lockedUntilElapsed = prefs.getLong(KEY_PIN_LOCKED_UNTIL, 0L),
        )
        val storedBoot = prefs.getString(KEY_PIN_BOOT, "").orEmpty()
        val read = readKernelBootId()
        val aligned = PinThrottle.reconcile(stored, storedBoot, read, nowElapsed)
        val currentBoot = PinThrottle.bootIdOrNull(read)
        if (currentBoot != null && (aligned != stored || storedBoot != currentBoot)) {
            persistPinThrottle(aligned, currentBoot)
        }
        return aligned
    }

    fun savePinThrottle(state: PinThrottleState) {
        val boot = PinThrottle.bootIdOrNull(readKernelBootId())
            ?: prefs.getString(KEY_PIN_BOOT, "").orEmpty()
        persistPinThrottle(state, boot)
    }

    private fun persistPinThrottle(state: PinThrottleState, bootId: String) {
        prefs.edit()
            .putInt(KEY_PIN_FAILURES, state.failures)
            .putLong(KEY_PIN_LOCKED_UNTIL, state.lockedUntilElapsed)
            .putString(KEY_PIN_BOOT, bootId)
            .commit()
    }

    private fun readKernelBootId(): String? {
        return runCatching {
            java.io.File("/proc/sys/kernel/random/boot_id").readText()
        }.getOrNull()
    }

    fun setWarmupOnBoot(enabled: Boolean) {
        prefs.edit().putBoolean(NotesPrefs.WARMUP_ON_BOOT, enabled).commit()
        _warmupOnBoot.value = enabled
        mirrorWidgetPrefs()
    }

    fun setRecognizer(value: String) {
        synchronized(recognizerWrite) {
            val stored = NotesPrefs.stackOf(value)
            prefs.edit().putString(NotesPrefs.RECOGNIZER, stored).commit()
            _recognizer.value = stored
            mirrorWidgetPrefs()
        }
    }

    /** Rewrites a legacy `tone` / `system` value to the v3 stack once. */
    fun migrateStack() {
        synchronized(recognizerWrite) {
            val raw = prefs.getString(NotesPrefs.RECOGNIZER, null)
            val stack = NotesPrefs.stackOf(raw)
            if (raw == stack && _recognizer.value == stack) {
                mirrorWidgetPrefs()
                return
            }
            prefs.edit().putString(NotesPrefs.RECOGNIZER, stack).commit()
            _recognizer.value = stack
            mirrorWidgetPrefs()
            AppLog.i("Settings", "stack $raw -> $stack")
        }
    }

    private fun mirrorWidgetPrefs() {
        NotesPrefs.open(appContext)
            .edit()
            .putBoolean(NotesPrefs.WARMUP_ON_BOOT, _warmupOnBoot.value)
            .putString(NotesPrefs.RECOGNIZER, _recognizer.value)
            .commit()
    }

    private fun readModelFlags(): Map<ModelKind, Boolean> {
        val stored = linkedMapOf<ModelKind, Boolean>()
        ModelKind.entries.forEach { kind ->
            val key = modelKey(kind)
            if (prefs.contains(key)) stored[kind] = prefs.getBoolean(key, true)
        }
        return stored
    }

    private fun modelKey(kind: ModelKind) = "model_enabled_${kind.name}"

    private companion object {
        const val KEY_PIN = "pin_hash"
        const val KEY_PIN_FAILURES = "pin_failures"
        const val KEY_PIN_LOCKED_UNTIL = "pin_locked_until_elapsed"
        const val KEY_PIN_BOOT = "pin_boot_id"
        const val KEY_DEEPSEEK = "deepseek_api_key"
        const val KEY_AI_CONSENT = "ai_cloud_consent"
    }
}

internal fun openSecurePrefs(context: Context): SharedPreferences {
    return runCatching {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            SECURE_PREFS,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }.getOrElse {
        context.getSharedPreferences(SECURE_PREFS_FALLBACK, Context.MODE_PRIVATE)
    }
}

/** Old installs stored the theme next to the PIN. Callers skip this once the plain key exists. */
internal fun readLegacyThemeName(context: Context): String? {
    return openSecurePrefs(context).getString(NotesPrefs.THEME_MODE, null)
}

private const val SECURE_PREFS = "notes_secure"
private const val SECURE_PREFS_FALLBACK = "notes_secure_fallback"
