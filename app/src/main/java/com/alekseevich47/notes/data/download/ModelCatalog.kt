package com.alekseevich47.notes.data.download

enum class ModelKind(
    val folder: String,
    val title: String,
    val detail: String,
    val inSettings: Boolean = true,
) {
    T_ONE(
        folder = "t-one",
        title = "T-one",
        detail = "Потоковое распознавание на устройстве",
    ),
    GIGA_AM(
        folder = "gigaam",
        title = "GigaAM v3",
        detail = "Финальная обработка текста.",
    ),
    GIGA_V4(
        folder = "gigaam-v4",
        title = "GigaAM v4",
        detail = "Итоговая обработка текста.",
    ),
    SILERO_VAD(
        folder = "silero-vad",
        title = "Silero VAD",
        detail = "Детектор речи",
        inSettings = false,
    ),
    GTCRN(
        folder = "gtcrn",
        title = "GTCRN",
        detail = "Шумоподавление",
        inSettings = false,
    ),
    DPDFNET(
        folder = "dpdfnet",
        title = "DPDFNet",
        detail = "Шумоподавление",
        inSettings = false,
    ),
}

data class ModelFile(
    val name: String,
    val url: String,
)

object ModelCatalog {
    private const val TONE =
        "https://huggingface.co/csukuangfj/sherpa-onnx-streaming-t-one-russian-2025-09-08/resolve/main/"
    private const val GIGA =
        "https://huggingface.co/Alexxerm/gigaam-v3-e2e-rnnt-sherpa-onnx/resolve/main/"
    private const val GIGA_V4 =
        "https://huggingface.co/csukuangfj/sherpa-onnx-nemo-transducer-punct-giga-am-v4-ru-en-2026-11-28/resolve/main/"
    private const val VAD =
        "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/silero_vad.onnx"
    private const val GTCRN =
        "https://github.com/k2-fsa/sherpa-onnx/releases/download/speech-enhancement-models/gtcrn_simple.onnx"
    private const val DPDF =
        "https://github.com/k2-fsa/sherpa-onnx/releases/download/speech-enhancement-models/dpdfnet2.onnx"

    fun files(kind: ModelKind): List<ModelFile> = when (kind) {
        ModelKind.T_ONE -> listOf(
            ModelFile("model.onnx", TONE + "model.onnx"),
            ModelFile("tokens.txt", TONE + "tokens.txt"),
        )
        ModelKind.GIGA_AM -> listOf(
            ModelFile("encoder.int8.onnx", GIGA + "encoder.int8.onnx"),
            ModelFile("decoder.onnx", GIGA + "decoder.onnx"),
            ModelFile("joiner.onnx", GIGA + "joiner.onnx"),
            ModelFile("tokens.txt", GIGA + "tokens.txt"),
        )
        ModelKind.GIGA_V4 -> listOf(
            ModelFile("encoder.int8.onnx", GIGA_V4 + "encoder.int8.onnx"),
            ModelFile("decoder.onnx", GIGA_V4 + "decoder.onnx"),
            ModelFile("joiner.onnx", GIGA_V4 + "joiner.onnx"),
            ModelFile("tokens.txt", GIGA_V4 + "tokens.txt"),
        )
        ModelKind.SILERO_VAD -> listOf(ModelFile("silero_vad.onnx", VAD))
        ModelKind.GTCRN -> listOf(ModelFile("gtcrn_simple.onnx", GTCRN))
        ModelKind.DPDFNET -> listOf(ModelFile("dpdfnet2.onnx", DPDF))
    }
}
