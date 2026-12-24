package com.alekseevich47.notes.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.alekseevich47.notes.BuildConfig
import androidx.hilt.navigation.compose.hiltViewModel
import com.alekseevich47.notes.data.download.DownloadStatus
import com.alekseevich47.notes.data.download.ModelCardState
import com.alekseevich47.notes.data.download.ModelKind
import com.alekseevich47.notes.data.secure.NotesPrefs
import com.alekseevich47.notes.domain.ThemeMode
import com.alekseevich47.notes.domain.WallpaperId
import com.alekseevich47.notes.stt.RecognitionTuning
import com.alekseevich47.notes.stt.sanitized
import com.alekseevich47.notes.log.AppLog
import com.alekseevich47.notes.ui.components.AppGlassAction
import com.alekseevich47.notes.ui.components.smartClickable
import com.alekseevich47.notes.ui.components.AppGlassProgress
import com.alekseevich47.notes.ui.components.AppGlassSegmented
import com.alekseevich47.notes.ui.components.AppGlassSelector
import com.alekseevich47.notes.ui.components.AppGlassSlider
import com.alekseevich47.notes.ui.components.AppGlassToggle
import com.alekseevich47.notes.ui.components.LiquidGlassPlate
import com.alekseevich47.notes.ui.components.ModelActivityBadge
import com.alekseevich47.notes.ui.components.PinDialog
import com.alekseevich47.notes.ui.legal.TermsDialog
import com.alekseevich47.notes.ui.theme.NotesDangerDeep
import com.alekseevich47.notes.ui.theme.NotesFont
import com.alekseevich47.notes.ui.theme.NotesPurple
import com.alekseevich47.notes.ui.theme.WallpaperCatalog
import com.alekseevich47.notes.ui.theme.isLightNotesTheme

@Composable
fun SettingsScreen(
    onToast: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val theme by viewModel.theme.collectAsStateWithLifecycle()
    val lightWallpaper by viewModel.lightWallpaper.collectAsStateWithLifecycle()
    val darkWallpaper by viewModel.darkWallpaper.collectAsStateWithLifecycle()
    val pin by viewModel.pinHash.collectAsStateWithLifecycle()
    val models by viewModel.models.collectAsStateWithLifecycle()
    val modelEnabled by viewModel.modelEnabled.collectAsStateWithLifecycle()
    val warmup by viewModel.warmupOnBoot.collectAsStateWithLifecycle()
    val warmupAvailable = viewModel.warmupAvailable
    val stack by viewModel.stack.collectAsStateWithLifecycle()
    val tuning by viewModel.tuning.collectAsStateWithLifecycle()
    val hasDeepSeekKey by viewModel.hasDeepSeekKey.collectAsStateWithLifecycle()
    var deepSeekKey by remember { mutableStateOf("") }
    val context = LocalContext.current
    var pinMode by remember { mutableStateOf<PinMode?>(null) }
    var firstPin by remember { mutableStateOf<String?>(null) }
    var pinError by remember { mutableStateOf<String?>(null) }
    var pinLockedUntil by remember { mutableLongStateOf(0L) }
    var changeStep by remember { mutableStateOf(ChangeStep.CURRENT) }
    var showTerms by rememberSaveable { mutableStateOf(false) }
    var showReport by rememberSaveable { mutableStateOf(false) }
    var devUnlocked by remember { mutableStateOf(false) }
    var askDevPin by remember { mutableStateOf(false) }
    var devPinError by remember { mutableStateOf<String?>(null) }
    var showAppearance by rememberSaveable { mutableStateOf(false) }
    val wallpaperId = if (theme == ThemeMode.DARK) darkWallpaper else lightWallpaper

    if (showAppearance) {
        BackHandler { showAppearance = false }
        AppearanceScreen(
            theme = theme,
            wallpaperId = wallpaperId,
            onTheme = viewModel::setTheme,
            onWallpaper = viewModel::setWallpaper,
            onBack = { showAppearance = false },
            modifier = modifier,
        )
        return
    }

    Column(modifier.fillMaxSize()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 18.dp),
        ) {
            Text(
                "Настройки",
                style = MaterialTheme.typography.displaySmall,
                fontFamily = NotesFont,
                modifier = Modifier.weight(1f),
            )
            ModelActivityBadge()
        }
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 18.dp, bottom = 130.dp)
                .clip(RoundedCornerShape(28.dp)),
        ) {
        LiquidGlassPlate(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
        ) {
        Column(Modifier.padding(16.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .smartClickable { showAppearance = true }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Тема",
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = NotesFont,
                )
                Text(
                    themeCaption(theme, wallpaperId),
                    fontFamily = NotesFont,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Icon(
                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(22.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                SettingsCopy.WARMUP_TITLE,
                modifier = Modifier
                    .weight(1f)
                    .then(
                        if (warmupAvailable) {
                            Modifier.smartClickable(onClick = viewModel::openWarmupPowerSettings)
                        } else {
                            Modifier
                        },
                    ),
                style = MaterialTheme.typography.titleMedium,
                fontFamily = NotesFont,
            )
            AppGlassToggle(
                checked = warmup && warmupAvailable,
                onCheckedChange = viewModel::setWarmupOnBoot,
                enabled = warmupAvailable,
            )
        }
        Text(
            if (warmupAvailable) SettingsCopy.WARMUP_SUBTITLE else SettingsCopy.WARMUP_UNAVAILABLE,
            modifier = Modifier.then(
                if (warmupAvailable) {
                    Modifier.smartClickable(onClick = viewModel::openWarmupPowerSettings)
                } else {
                    Modifier
                },
            ),
            fontFamily = NotesFont,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(22.dp))
        SectionLabel("Модели распознавания")
        Text(
            SettingsCopy.MODELS,
            fontFamily = NotesFont,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(10.dp))
        AppGlassSegmented(
            labels = listOf("GigaAM v3", "GigaAM v4"),
            selectedIndex = if (stack == NotesPrefs.STACK_V4) 1 else 0,
            onSelected = { index ->
                viewModel.setStack(if (index == 1) NotesPrefs.STACK_V4 else NotesPrefs.STACK_V3)
            },
            modifier = Modifier.fillMaxWidth(),
            thumbColor = if (isLightNotesTheme()) Color.White else NotesPurple.copy(alpha = 0.88f),
        )
        Text(
            if (stack == NotesPrefs.STACK_V4) {
                "Живой текст — T-one, итоговая запись — GigaAM v4."
            } else {
                "Живой текст — T-one, итоговая запись — GigaAM v3."
            },
            modifier = Modifier.padding(top = 8.dp, bottom = 10.dp),
            fontFamily = NotesFont,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        models.filter { card ->
            if (stack == NotesPrefs.STACK_V4) card.kind == ModelKind.T_ONE || card.kind == ModelKind.GIGA_V4
            else card.kind == ModelKind.T_ONE || card.kind == ModelKind.GIGA_AM
        }.forEach { card ->
            val enabled = modelEnabled[card.kind] != false
            ModelCard(
                card = card,
                enabled = enabled,
                onDownload = { viewModel.startDownload(card.kind) },
                onPause = { viewModel.pauseDownload(card.kind) },
                onStop = { viewModel.stopDownload(card.kind) },
                onToggle = { viewModel.setModelEnabled(card.kind, !enabled) },
                onDelete = { viewModel.deleteModel(card.kind) },
            )
            Spacer(Modifier.height(10.dp))
        }
        Spacer(Modifier.height(12.dp))
        SectionLabel("ИИ")
        Text(
            "DeepSeek Flash, без рассуждений. Ключ вводите сами, он хранится только на устройстве. Текст заметки отправляется после отдельного согласия.",
            fontFamily = NotesFont,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = deepSeekKey,
            onValueChange = { deepSeekKey = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            label = {
                Text(if (hasDeepSeekKey) "Новый ключ DeepSeek" else "Ключ DeepSeek", fontFamily = NotesFont)
            },
        )
        ActionText("Сохранить ключ") {
            if (deepSeekKey.trim().length < 10) onToast("Введите ключ DeepSeek")
            else {
                viewModel.saveDeepSeekKey(deepSeekKey)
                deepSeekKey = ""
                onToast("Ключ сохранён")
            }
        }
        if (hasDeepSeekKey) {
            ActionText("Удалить ключ") {
                viewModel.clearDeepSeekKey()
                onToast("Ключ удалён")
            }
        }
        Spacer(Modifier.height(12.dp))
        DeveloperSection(
            unlocked = devUnlocked,
            tuning = tuning,
            onUnlock = {
                devPinError = null
                askDevPin = true
            },
            onChange = viewModel::setTuning,
        )
        Spacer(Modifier.height(12.dp))
        SectionLabel("PIN")
        Text(
            SettingsCopy.PIN,
            fontFamily = NotesFont,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(8.dp))
        if (pin.isNullOrBlank()) {
            ActionText("Задать PIN") {
                firstPin = null
                pinError = null
                pinMode = PinMode.CREATE
            }
        } else {
            ActionText("Сменить PIN") {
                firstPin = null
                pinError = null
                changeStep = ChangeStep.CURRENT
                viewModel.clearPinVerified()
                pinLockedUntil = viewModel.pinLockDeadline()
                pinMode = PinMode.CHANGE
            }
            ActionText("Удалить PIN") {
                pinError = null
                pinLockedUntil = viewModel.pinLockDeadline()
                pinMode = PinMode.CLEAR
            }
        }
        Spacer(Modifier.height(22.dp))
        SectionLabel("Loomixx")
        Text(
            SettingsCopy.versionLabel(BuildConfig.VERSION_NAME),
            fontFamily = NotesFont,
            fontWeight = FontWeight.SemiBold,
        )
        ContactLink(
            icon = {
                Icon(
                    Icons.Outlined.Email,
                    contentDescription = null,
                    tint = NotesPurple,
                    modifier = Modifier.size(18.dp),
                )
            },
            label = SettingsCopy.EMAIL,
        ) {
            context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${SettingsCopy.EMAIL}")))
        }
        ContactLink(
            icon = {
                Icon(
                    TelegramPlane,
                    contentDescription = null,
                    tint = NotesPurple,
                    modifier = Modifier.size(18.dp),
                )
            },
            label = SettingsCopy.TELEGRAM_HANDLE,
        ) {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(SettingsCopy.TELEGRAM_URL)))
        }
        Spacer(Modifier.height(22.dp))
        SectionLabel("Диагностика")
        ActionText("Сообщить об ошибке") { showReport = true }
        ActionText("Отправить лог") {
            runCatching { AppLog.share(context) }
                .onFailure { onToast("Не удалось отправить лог") }
        }
        ActionText("Правила использования") { showTerms = true }
        if (showTerms) {
            TermsDialog(onClose = { showTerms = false })
        }
        }
        }
        }
    }

    if (showReport) {
        BugReportDialog(
            onDismiss = { showReport = false },
            onToast = onToast,
        )
    }

    if (askDevPin) {
        PinDialog(
            title = "Для разработчика",
            subtitle = "Введите PIN",
            error = devPinError,
            onSubmit = { pin ->
                if (DeveloperAccess.accepts(pin)) {
                    devUnlocked = true
                    askDevPin = false
                    devPinError = null
                } else {
                    devPinError = "Неверный PIN"
                }
            },
            onDismiss = {
                askDevPin = false
                devPinError = null
            },
        )
    }

    val mode = pinMode
    if (mode != null) {
        val title = when (mode) {
            PinMode.CREATE -> if (firstPin == null) "Новый PIN" else "Повторите PIN"
            PinMode.CHANGE -> when (changeStep) {
                ChangeStep.CURRENT -> "Текущий PIN"
                ChangeStep.NEW -> "Новый PIN"
                ChangeStep.REPEAT -> "Повторите PIN"
            }
            PinMode.CLEAR -> "Текущий PIN"
        }
        val lockApplies = mode == PinMode.CLEAR || (mode == PinMode.CHANGE && changeStep == ChangeStep.CURRENT)
        PinDialog(
            title = title,
            subtitle = "4 цифры",
            error = pinError,
            lockedUntilElapsed = if (lockApplies) pinLockedUntil else 0L,
            onSubmit = { value ->
                when (mode) {
                    PinMode.CREATE -> {
                        val draft = firstPin
                        if (draft == null) {
                            firstPin = value
                            pinError = null
                        } else {
                            when (viewModel.submitNewPin(draft, value)) {
                                SettingsViewModel.PinChange.SAVED -> {
                                    pinMode = null
                                    onToast("PIN сохранён")
                                }
                                SettingsViewModel.PinChange.MISMATCH -> {
                                    firstPin = null
                                    pinError = "Не совпало, начните снова"
                                }
                                SettingsViewModel.PinChange.RESET -> {
                                    pinMode = null
                                    onToast("PIN сброшен")
                                }
                                SettingsViewModel.PinChange.REJECTED -> {
                                    pinError = "Неверный PIN"
                                }
                            }
                        }
                    }
                    PinMode.CHANGE -> when (changeStep) {
                        ChangeStep.CURRENT -> {
                            if (viewModel.verifyCurrentPin(value)) {
                                changeStep = ChangeStep.NEW
                                pinError = null
                                pinLockedUntil = 0L
                            } else {
                                pinError = "Неверный PIN"
                                pinLockedUntil = viewModel.pinLockDeadline()
                            }
                        }
                        ChangeStep.NEW -> {
                            firstPin = value
                            changeStep = ChangeStep.REPEAT
                            pinError = null
                        }
                        ChangeStep.REPEAT -> {
                            when (viewModel.submitNewPin(firstPin.orEmpty(), value)) {
                                SettingsViewModel.PinChange.SAVED -> {
                                    pinMode = null
                                    onToast("PIN сохранён")
                                }
                                SettingsViewModel.PinChange.MISMATCH -> {
                                    firstPin = null
                                    changeStep = ChangeStep.NEW
                                    pinError = "Не совпало, начните снова"
                                }
                                SettingsViewModel.PinChange.RESET -> {
                                    pinMode = null
                                    onToast("PIN сброшен")
                                }
                                SettingsViewModel.PinChange.REJECTED -> {
                                    firstPin = null
                                    changeStep = ChangeStep.CURRENT
                                    pinError = "Неверный PIN"
                                }
                            }
                        }
                    }
                    PinMode.CLEAR -> {
                        if (viewModel.clearWith(value)) {
                            pinMode = null
                            onToast("PIN удалён")
                        } else {
                            pinError = "Неверный PIN"
                            pinLockedUntil = viewModel.pinLockDeadline()
                        }
                    }
                }
            },
            onDismiss = {
                pinMode = null
                viewModel.clearPinVerified()
            },
        )
    }
}

private enum class PinMode { CREATE, CHANGE, CLEAR }

private enum class ChangeStep { CURRENT, NEW, REPEAT }

@Composable
private fun StackChip(
    label: String,
    selected: Boolean,
    badge: String? = null,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) NotesPurple else MaterialTheme.colorScheme.surfaceVariant)
            .smartClickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
            fontFamily = NotesFont,
            fontWeight = FontWeight.Medium,
        )
        if (badge != null) {
            Text(
                badge,
                modifier = Modifier
                    .padding(start = 6.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (selected) Color.White.copy(alpha = 0.22f) else NotesPurple)
                    .padding(horizontal = 6.dp, vertical = 1.dp),
                color = Color.White,
                fontFamily = NotesFont,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
            )
        }
    }
}

@Composable
private fun DeveloperSection(
    unlocked: Boolean,
    tuning: RecognitionTuning.Values,
    onUnlock: () -> Unit,
    onChange: (RecognitionTuning.Values) -> Unit,
) {
    if (!unlocked) {
        Column(Modifier.fillMaxWidth().smartClickable(onClick = onUnlock)) {
            SectionLabel("Для разработчика")
            Text(
                "Для открытия этого раздела необходимо нажать на этот блок и ввести сервисный PIN",
                fontFamily = NotesFont,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        return
    }
    SectionLabel("Для разработчика")
    Text(
        "Нажмите на название параметра, чтобы прочитать, как он влияет на распознавание.",
        fontFamily = NotesFont,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
    DevSlider(
        "Порог детектора речи",
        tuning.vadThreshold,
        0.3f..0.8f,
        2,
        "Silero VAD решает, есть ли в куске речь. Порог — насколько уверенно звук должен быть речью, чтобы его оставить.\nВ большую сторону тихие и нечёткие фразы отбрасываются, в текст попадает меньше шума.\nВ меньшую сторону детектор берёт тихую речь и заодно шорох и шум.",
    ) { onChange(tuning.copy(vadThreshold = it)) }
    DevSlider(
        "Мин. пауза, с",
        tuning.vadMinSilenceSec,
        0.2f..1.2f,
        2,
        "Сколько тишины нужно, чтобы разрезать запись на отдельные фразы.\nВ большую сторону фразы дольше остаются одним куском, короткая пауза не режет предложение.\nВ меньшую сторону режет на коротких паузах, кусков больше, слово на границе паузы может разъехаться.",
    ) { onChange(tuning.copy(vadMinSilenceSec = it)) }
    DevSlider(
        "Мин. речь, с",
        tuning.vadMinSpeechSec,
        0.15f..1f,
        2,
        "Короче этого кусок не считается речью и не распознаётся.\nВ большую сторону короткие слова и междометия пропадают.\nВ меньшую сторону короткие звуки остаются, вместе с ними чаще остаётся щелчок или шум.",
    ) { onChange(tuning.copy(vadMinSpeechSec = it)) }
    DevSlider(
        "Макс. кусок, с",
        tuning.vadMaxSpeechSec,
        8f..25f,
        0,
        "Длиннее этого кусок всё равно разрезается, даже без паузы. Модель обучена на фразах примерно до 30 секунд.\nВ большую сторону куски длиннее, прогонов меньше, длинная фраза тяжелее для телефона.\nВ меньшую сторону куски короче, прогонов больше, длинная заметка режется надёжнее, на стыках может появиться шов.",
    ) { onChange(tuning.copy(vadMaxSpeechSec = it)) }
    DevSwitch(
        "Нормализация громкости",
        tuning.normalize,
        "Перед распознаванием пик громкости куска подтягивается к заданному уровню. Сохранённый файл не меняется.\nВключённая делает тихую запись громче для модели.\nВыключенная отдаёт модели исходную громкость.",
    ) { onChange(tuning.copy(normalize = it)) }
    DevSlider(
        "Пик, dBFS",
        tuning.targetDb,
        -12f..-1f,
        0,
        "К какому пику подтягивается громкость, если нормализация включена. 0 дБ — максимум, −12 тише, чем −1.\nВ большую сторону, ближе к нулю, запись становится громче. Слишком близко к нулю тихие места поднимаются сильнее и могут упираться в потолок.\nВ меньшую сторону запись остаётся тише, тихая речь может не дотягивать до модели.",
    ) { onChange(tuning.copy(targetDb = it)) }
    DevSwitch(
        "Срез низких частот",
        tuning.highpass,
        "Фильтр убирает гул ниже выбранной частоты. Сохранённый файл не меняется.\nВключённый срезает низкий гул и часть баса.\nВыключенный оставляет низ как в записи.",
    ) { onChange(tuning.copy(highpass = it)) }
    DevSlider(
        "Срез, Гц",
        tuning.highpassHz,
        40f..160f,
        0,
        "Ниже этой частоты звук ослабляется, если срез включён.\nВ большую сторону срезается более широкая полоса низа, голос становится тоньше, гул уходит сильнее.\nВ меньшую сторону остаётся больше низа, уходит только самый глубокий гул.",
    ) { onChange(tuning.copy(highpassHz = it)) }
    DevSlider(
        "Пути beam search",
        tuning.beamPaths.toFloat(),
        1f..8f,
        0,
        "Сколько вариантов фразы модель держит одновременно. Один путь — почти жадный поиск, одна гипотеза.\nВ большую сторону имена и спорные слова выбираются точнее, финальное распознавание дольше. Смена перезагружает модель.\nВ меньшую сторону распознавание быстрее, модель раньше фиксирует один вариант и чаще ошибается в похожих словах.",
    ) { onChange(tuning.copy(beamPaths = it.toInt())) }
    DevSlider(
        "Вес подсказок",
        tuning.hotwordScore,
        0.5f..3f,
        1,
        "Насколько сильно слова из списка подсказок перетягивают результат.\nВ большую сторону подсказка побеждает даже на неясном звуке и может подставить слово, которого не было. Смена перезагружает модель.\nВ меньшую сторону список почти не влияет.",
    ) { onChange(tuning.copy(hotwordScore = it)) }
    HintText(
        "Шумоподавление",
        "Нейросеть чистит шум перед GigaAM. Модель обучена на шумных записях, поэтому очистка иногда добавляет свои искажения.\nВыкл оставляет звук как есть.\nАвто чистит только тихую запись.\nGTCRN и DPDFNet чистят каждый кусок. DPDFNet тяжелее.",
        Modifier.padding(top = 8.dp, bottom = 8.dp),
    )
    AppGlassSelector(
        labels = listOf("Выкл", "Авто", "GTCRN", "DPDFNet"),
        selectedIndex = when (tuning.denoise) {
            RecognitionTuning.DENOISE_AUTO -> 1
            RecognitionTuning.DENOISE_GTCRN -> 2
            RecognitionTuning.DENOISE_DPDF -> 3
            else -> 0
        },
        onSelected = { index ->
            val mode = when (index) {
                1 -> RecognitionTuning.DENOISE_AUTO
                2 -> RecognitionTuning.DENOISE_GTCRN
                3 -> RecognitionTuning.DENOISE_DPDF
                else -> RecognitionTuning.DENOISE_OFF
            }
            onChange(tuning.copy(denoise = mode))
        },
        modifier = Modifier.fillMaxWidth(),
    )
    HintText(
        "Подсказки, по одной в строке",
        "Слова и фразы, которые финальное распознавание чаще выбирает вместо похожих. Каждая строка — отдельная подсказка.\nЧем больше слов в списке и чем выше их вес, тем чаще модель подставляет именно их.\nПустой список ни на что не влияет.",
        Modifier.padding(top = 8.dp),
    )
    OutlinedTextField(
        value = tuning.hotwords,
        onValueChange = { onChange(tuning.copy(hotwords = it)) },
        modifier = Modifier.fillMaxWidth(),
        minLines = 2,
    )
}

@Composable
private fun DevSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    decimals: Int,
    hint: String,
    onChange: (Float) -> Unit,
) {
    var local by remember(value) { mutableStateOf(value) }
    HintText(
        "$label: ${"%.${decimals}f".format(local)}",
        hint,
        Modifier.padding(top = 8.dp),
    )
    AppGlassSlider(
        value = local.coerceIn(range),
        onValueChange = {
            local = it
            onChange(it)
        },
        valueRange = range,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun DevSwitch(
    label: String,
    checked: Boolean,
    hint: String,
    onChange: (Boolean) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        HintText(label, hint, Modifier.weight(1f))
        AppGlassToggle(
            checked = checked,
            onCheckedChange = onChange,
        )
    }
}

@Composable
private fun HintText(text: String, hint: String, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    androidx.compose.foundation.layout.Box(modifier) {
        Text(
            text,
            modifier = Modifier.smartClickable { open = true },
            fontFamily = NotesFont,
            style = MaterialTheme.typography.bodyMedium,
        )
        if (open) {
            Popup(
                alignment = Alignment.TopStart,
                onDismissRequest = { open = false },
                properties = PopupProperties(
                    focusable = true,
                    dismissOnBackPress = true,
                    dismissOnClickOutside = true,
                ),
            ) {
                Text(
                    hint,
                    modifier = Modifier
                        .widthIn(max = 300.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(12.dp),
                    fontFamily = NotesFont,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

private fun themeCaption(theme: ThemeMode, wallpaperId: WallpaperId): String {
    val scheme = if (theme == ThemeMode.DARK) "Тёмная" else "Светлая"
    val background = WallpaperCatalog.spec(wallpaperId).label
    return "$scheme · $background"
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontFamily = NotesFont, modifier = Modifier.padding(bottom = 8.dp))
}

@Composable
private fun ThemeChip(
    label: String,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Text(
        label,
        modifier = Modifier
            .then(if (enabled) Modifier else Modifier.alpha(0.4f))
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) NotesPurple else MaterialTheme.colorScheme.surfaceVariant)
            .smartClickable(onClick = onClick)
            .then(if (enabled) Modifier else Modifier.semantics { disabled() })
            .padding(horizontal = 12.dp, vertical = 8.dp),
        color = if (selected) androidx.compose.ui.graphics.Color.White else MaterialTheme.colorScheme.onSurface,
        fontFamily = NotesFont,
        fontWeight = FontWeight.Medium,
    )
}

@Composable
private fun ModelCard(
    card: ModelCardState,
    enabled: Boolean,
    onDownload: () -> Unit,
    onPause: () -> Unit,
    onStop: () -> Unit,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
    ) {
        Text(card.kind.title, fontFamily = NotesFont, fontWeight = FontWeight.SemiBold)
        Text(card.kind.detail, fontFamily = NotesFont, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        if (card.status == DownloadStatus.DOWNLOADING || card.status == DownloadStatus.PAUSED) {
            Spacer(Modifier.height(8.dp))
            AppGlassProgress(
                progress = card.progress.coerceIn(0f, 1f),
                modifier = Modifier.fillMaxWidth(),
            )
            Text("${(card.progress * 100).toInt()}%", fontFamily = NotesFont, modifier = Modifier.padding(top = 4.dp))
        }
        card.error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, fontFamily = NotesFont, modifier = Modifier.padding(top = 4.dp))
        }
        Spacer(Modifier.height(8.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            when (card.status) {
                DownloadStatus.NOT_INSTALLED, DownloadStatus.FAILED -> RowAction("Скачать", onDownload)
                DownloadStatus.DOWNLOADING -> {
                    RowAction("Пауза", onPause)
                    RowAction("Стоп", onStop)
                }
                DownloadStatus.PAUSED -> {
                    RowAction("Продолжить", onDownload)
                    RowAction("Стоп", onStop)
                }
                DownloadStatus.INSTALLED -> {
                    RowAction(SettingsCopy.modelSwitchLabel(enabled), onToggle)
                    RowAction("Удалить", onDelete)
                }
            }
        }
    }
}

@Composable
private fun ActionText(label: String, onClick: () -> Unit) {
    SettingsAction(label, onClick, modifier = Modifier.padding(vertical = 4.dp))
}

@Composable
private fun RowScope.RowAction(label: String, onClick: () -> Unit) {
    SettingsAction(label, onClick)
}

@Composable
private fun SettingsAction(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val light = isLightNotesTheme()
    val destructive = label.startsWith("Удалить")
    AppGlassAction(
        label = label,
        onClick = onClick,
        modifier = modifier,
        destructive = destructive && !light,
        emphasized = !light && !destructive,
        plain = light,
        labelColor = when {
            !light -> Color.Unspecified
            destructive -> NotesDangerDeep
            else -> Color.Black
        },
    )
}

@Composable
private fun ContactLink(
    icon: @Composable () -> Unit,
    label: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .smartClickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        icon()
        Text(label, color = NotesPurple, fontFamily = NotesFont)
    }
}

private val TelegramPlane: ImageVector = ImageVector.Builder(
    name = "TelegramPlane",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).apply {
    addPath(
        pathData = PathParser().parsePathString(
            "M9.78,18.65l0.28,-4.23l7.68,-6.92c0.34,-0.31 -0.07,-0.46 -0.52,-0.19L7.74,13.3L3.64,12c-0.88,-0.25 -0.89,-0.86 0.2,-1.3l15.97,-6.16c0.73,-0.33 1.43,0.18 1.15,1.3l-2.72,12.81c-0.19,0.91 -0.74,1.13 -1.5,0.7L12.6,16.3l-1.99,1.93c-0.23,0.23 -0.42,0.42 -0.83,0.42z",
        ).toNodes(),
        fill = SolidColor(Color.Black),
    )
}.build()
