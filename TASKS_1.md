# TASKS_1 — Экран редактора заметки (UI-полировка)

Стек: Kotlin, Jetpack Compose, Material3, `liquidGlass`. Логику плеера/БД не трогаем — только UI.
Номера строк приблизительные (`rg` по имени символа).

## Файлы

**Редактировать**
| Файл | Что |
|---|---|
| `app/src/main/java/com/alekseevich47/notes/ui/notes/EditorScreen.kt` | карточка заметки (~340–405), бейдж, плеер (~555–597), undo/redo (~612–624), вызов `EditorHeader` (~626–645), `NoteTextBlock` (~948, отступ 20.dp) |
| `app/src/main/java/com/alekseevich47/notes/ui/notes/NoteChrome.kt` | `EditorHeader` (~217), `TextAiSwitch`, `NotePickerChip` |
| `app/src/main/java/com/alekseevich47/notes/ui/player/NotePlayerBar.kt` | весь плеер (155 строк) |

**Только читать (по необходимости)**
| Файл | Зачем |
|---|---|
| `ui/editor/RichEditor.kt` (~1119 `padding(top = 8.dp)`) | внутренний top-padding текстового поля |
| `ui/editor/TableEditor.kt` (~338 `start = 20.dp`) | горизонтальный отступ таблиц — выровнять с текстом |
| `ui/components/LiquidGlass.kt` | сигнатура `liquidGlass(...)` |
| `ui/theme/` (`NotesPurple`, `NotesFont`, `NotesMuted`) | токены цвета/шрифта |

**Не читать/не менять:** `player/NotePlayer.kt` (`setVolume`, `seekFraction`, `share` уже есть), `PlaybackService`, `domain/*`, `data/*`.

## Шаги

### 1. Контент карточки от верха блока; шапка
1. `EditorScreen.kt`: `cardInnerTop` — в режиме редактирования сейчас `headerDp` (источник отступа со скрина 1). Заменить на `12.dp` в обоих состояниях; удалить анимацию `cardInnerTop` или оставить константой.
2. Шапка в режиме редактирования должна лежать **внутри** границ карточки: `cardTop` при `editingChrome` = `0.dp` (карточка уходит под шапку/к верху) — сохранить, но шапку выровнять по `horizontal = 14.dp + 16.dp` карточки (внутренний отступ), см. п.3.
3. `NoteChrome.kt` → `EditorHeader`:
   - убрать `NotePickerChip` (и параметры `title`, `notes`, `noteId`, `onPick`); почистить вызов в `EditorScreen.kt` и неиспользуемые импорты/`onOpenNote`-связку, если больше нигде не нужна.
   - порядок: `[Назад]` · `Spacer(weight)` · `TextAiSwitch` (размеры прежние) · `Spacer(weight)` · `[Удалить]`. Для точного центра: `Box` + `Alignment.Center` для переключателя, Назад — `CenterStart`, Удалить — `CenterEnd`.
   - кнопку «Назад» сместить вправо: `padding(start = 16.dp + 14.dp)` от края экрана (в границы карточки). Подобрать так, чтобы при раскрытии шапка визуально была в пределах блока.
4. Контент карточки при `editingChrome`: `Column` начинается сразу с заголовка-строки (`noteStampCaption`) с `top = 12.dp`; шапку не резервировать через padding, а наложить поверх (она уже `align(TopCenter)`), при необходимости добавить `contentPadding` только у скролла тела, а не у карточки.

### 2. Карточка не пересекается с плеером
1. `EditorScreen.kt`: в `Column` карточки заменить `bottom = 12.dp` на `bottom = if (audioPath != null && !editingChrome) playerDp + 8.dp else 12.dp` (`playerDp = playerPx.toDp()`; плеер уже мерится `onSizeChanged`, плюс его внешний `vertical = 10.dp`).
2. Анимировать через `animateDpAsState(tween(320))`, как `cardTop`.
3. Убрать лишний `playerPx.toDp() + 16.dp` из bottom-padding тела (~547), если дублирует отступ, чтобы не было двойного зазора.
4. Результат: карточка заканчивается выше плеера, между ними зазор ≥ 8–12 dp; плеер — отдельный блок.

### 3. Бейдж «Голосовая заметка» — снизу слева
1. `EditorScreen.kt` (~357–376): убрать бейдж из верхней `Row`; оставить только `noteStampCaption`.
2. Внутри карточки добавить последним элементом `Column` (после `BoxWithConstraints`) `Text` с теми же стилями бейджа, `Modifier.align(Alignment.Start).padding(top = 8.dp)`. Показывать при `audioPath != null && !showAi`; скрывать при `formats.bodyFocused/editingCell` (`AnimatedVisibility` fade) — чтобы не перекрывался клавиатурой.

### 4. Отступ текста = отступу заголовка
1. `EditorScreen.kt` `NoteTextBlock` (~989): `Modifier.padding(horizontal = 20.dp)` → `Modifier` (ноль). Заголовок и подпись уже внутри `padding(horizontal = 16.dp)` карточки — текст выровняется автоматически.
2. `TableEditor.kt` (~338): `start = 20.dp` → `0.dp` / согласовать, чтобы таблицы не «выпирали» относительно текста.
3. Проверить `RichEditor.kt`: нет собственного start-padding у `BasicTextField`/декоратора (placeholder должен совпадать с текстом).

### 5. Аудиоплеер по референсу (скрин 3)
`NotePlayerBar.kt`:
1. Контейнер: `liquidGlass(RoundedCornerShape(28.dp))` оставить, фон светлый лавандовый, `padding(horizontal=12, vertical=10)`.
2. Ряд: Play/Pause 48.dp круг `NotesPurple` (иконка белая; ореол — доп. `Box` 56.dp, `NotesPurple.copy(alpha=.12f)`) → колонка (время `0:00 / 0:17` сверху + тонкий seek-bar) → иконка громкости → иконка «Поделиться» в том же стиле (размер/цвет как у громкости).
3. Seek-bar → **волна** (см. шаг 5a). `Slider` для прогресса удалить; `dragging/drag` логику заменить на `onProgressChange`/`onProgressChangeFinished` волны.
4. Громкость: заменить `Popup` с жёстким `offset=-168` на анимируемый:
   - `Popup` всегда композируется пока `visible || anim > 0`; внутри `AnimatedVisibility(visible = volumeOpen, enter = fadeIn + slideInVertically{it/3} + scaleIn(transformOrigin bottom-center), exit = обратное)`.
   - Позиция: `PopupPositionProvider` — над иконкой, по центру, зазор 8.dp (вместо хардкода `-168`).
   - Вертикальный слайдер без `rotationZ`-хака: `Layout`-обёртка с `rotate(270)` + корректный `layout` (иначе hit-area/измерение ломаются) или кастомный `pointerInput(detectVerticalDragGestures)`. Размер ~44×156.dp, стиль glass/белый, трек фиолетовый.
   - Автозакрытие: клик вне, и через ~2.5 с бездействия (`LaunchedEffect(volume)`).
   - `volume` брать из `NotePlayer` (если нет геттера — локально `rememberSaveable`; не менять `NotePlayer`).
5. A11y: `contentDescription`, `semantics { role = Role.Button }`, min touch 48.dp для иконок.

### 5a. Волна вместо полоски прокрутки
Библиотека: [lincollincol/compose-audiowaveform](https://github.com/lincollincol/compose-audiowaveform) (Apache-2.0, Canvas API). Выбранный на скрине вариант — **верхний ряд, центральная колонка**: стиль `Fill`, `WaveformAlignment.Center`, `AmplitudeType.Avg`, тонкие скруглённые «палочки» (малая `spikeWidth`, `spikeRadius` ≈ половина ширины), синий→зелёный градиент пройденной части, серые непройденные. Это пример `AudioWaveform(...)` из `AudioWaveformScreen.kt` сэмпла (параметры `style/spikeWidth/spikePadding/spikeRadius` там меняются слайдерами; фиксированного пресета нет).

1. **Зависимость** (`settings.gradle.kts`): добавить в `dependencyResolutionManagement.repositories` `maven("https://jitpack.io")` (сейчас только `google()`+`mavenCentral()`), в `app/build.gradle.kts`: `implementation("com.github.lincollincol:compose-audiowaveform:<последняя версия с Releases>")`. Проверить совместимость с текущим Compose BOM (`assembleDebug`); при конфликте (либа 2022 г., Material 1) — fallback: свой `Canvas`-composable с теми же параметрами, без зависимости.
2. **Параметры в `NotePlayerBar.kt`** (цвета из темы, без хардкода кроме градиента):
   ```
   AudioWaveform(
     modifier = Modifier.fillMaxWidth().height(32.dp),
     style = Fill, waveformAlignment = Center, amplitudeType = Avg,
     spikeWidth = 3.dp, spikePadding = 2.dp, spikeRadius = 2.dp,
     progressBrush = Brush.horizontalGradient(синий→зелёный/NotesPurple-вариант),
     waveformBrush = SolidColor(NotesPurple.copy(alpha = .20f)),
     progress = if (dragging) drag else fraction,
     amplitudes = amplitudes,
     onProgressChange = { dragging = true; drag = it },
     onProgressChangeFinished = { onSeek(drag); dragging = false })
   ```
   Время `0:00 / 0:17` остаётся над волной. Параметр `amplitudes: List<Int>` добавить в `NotePlayerBar`.
3. **Амплитуды** (новый небольшой файл `player/WaveformAmplitudes.kt`; читать только `player/WavAudio.kt` — есть `WavAudio.read(file): WavPcm?` с PCM):
   - `suspend fun amplitudes(file: File, buckets: Int = 64): List<Int>` — `Dispatchers.Default`, разбить PCM на `buckets` окон, взять peak/RMS окна → 0..255.
   - Кэш: `LruCache`/`Map<noteId+mtime, List<Int>>` в `NotePlayer` не добавлять; держать в `remember(path)` + `produceState` в `EditorScreen.kt` (пока грузится — плоская заглушка из мин. амплитуд, без мигания).
   - Без новых зависимостей (Amplituda не нужна: WAV уже собственный формат).
4. `EditorScreen.kt`: `val amps by produceState(emptyList<Int>(), current.audioPath) { value = withContext(Default){ WaveformAmplitudes.amplitudes(File(path)) } }` → передать в `NotePlayerBar`.
5. Касание/перемотка внутри `LazyColumn`/scroll: плеер вне скролла, конфликтов жестов нет; сохранить поведение seek только при `playback.engaged` (как сейчас).
6. Файлы: **править** `settings.gradle.kts`, `app/build.gradle.kts`, `NotePlayerBar.kt`, `EditorScreen.kt`; **создать** `player/WaveformAmplitudes.kt`; **читать** `player/WavAudio.kt`, `player/PlaybackSnapshot.kt`.
7. Тест: JVM-юнит `WaveformAmplitudesTest` (синтетический PCM → монотонность/длина списка/пустой файл), по образцу существующих тестов (`DownloadResume`).

### 6. Undo/Redo ближе к панели форматирования
`EditorScreen.kt` (~618): `bottom = formatDp + imeDp + 10.dp` → `bottom = formatDp + imeDp + 2.dp` (ориентир 2–4.dp). Проверить: кнопки не перекрывают панель и не обрезаются; `end = 22.dp` оставить.

## Проверка
- [ ] `./gradlew assembleDebug testDebugUnitTest`
- [ ] Вручную: вход/выход из редактирования (анимация без прыжков), заметка с аудио и без, с таблицей, режим ИИ, тёмная/светлая тема, поворот, маленький экран.
- [ ] Плеер: seek, play/pause, громкость (плавное появление вверх), share.
- [ ] После правок — `graphify update .` (если граф появится; сейчас `graphify-out/graph.json` отсутствует), коммит без `Co-authored-by: Cursor` trailer перед push.
