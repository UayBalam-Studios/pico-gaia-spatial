package com.uaybalam.gaia.core.editor

/** The editor's mode and selection (FR-04). Nothing here is saved. */
data class EditorState(
    val mode: EditorMode = EditorMode.Idle,
    val selectedUid: String? = null,
    val keepPlacing: Boolean = false,
)
