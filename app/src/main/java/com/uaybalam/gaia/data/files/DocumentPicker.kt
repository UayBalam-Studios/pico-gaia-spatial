package com.uaybalam.gaia.data.files

/** A file the user picked: its display name, its MIME type when the provider gives one, and its bytes (FR-36, FR-37). */
class PickedFile(val name: String, val mime: String?, val bytes: ByteArray)

sealed interface PickResult {
    class Picked(val file: PickedFile) : PickResult

    data object Cancelled : PickResult

    /** [reason] is an EVT word: `too_large` maps to "Couldn't read this file." like any other failure (F13). */
    data class Failed(val reason: String) : PickResult
}

/** Picks a file and reads it off Main, at most `ImportConfig.MAX_BYTES` (FR-37). Called on Main. */
interface DocumentPicker {
    suspend fun pick(mimeTypes: List<String>): PickResult

    companion object {
        const val TOO_LARGE = "too_large"
        const val UNREADABLE = "unreadable"
    }
}
