package com.jarvis.assistant

/**
 * Thin JNI bridge to the llama.cpp CPU inference runtime.
 * GGUF files stay in the app-private files/models directory.
 */
class LocalLlamaEngine {
    init { System.loadLibrary("jarvis-ai") }

    external fun loadModel(modelPath: String): String
    external fun generate(prompt: String, maxTokens: Int): String
    external fun release()
}
