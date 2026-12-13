package com.promenar.infinity.data.export

import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.session_export_label_user
import com.promenar.infinity.resources.session_export_label_assistant
import com.promenar.infinity.resources.session_export_label_tool
import com.promenar.infinity.resources.session_export_label_model
import com.promenar.infinity.resources.session_export_label_exported_at
import com.promenar.infinity.resources.session_export_thinking
import com.promenar.infinity.resources.session_export_attachments
import com.promenar.infinity.resources.session_export_label_no_messages
import com.promenar.infinity.resources.session_export_label_unreadable
import com.promenar.infinity.resources.session_export_label_image_alt
import com.promenar.infinity.resources.session_export_html_lang
import org.jetbrains.compose.resources.getString

internal suspend fun composeExportLabels() = ExportLabels(
    user = getString(Res.string.session_export_label_user),
    assistant = getString(Res.string.session_export_label_assistant),
    tool = getString(Res.string.session_export_label_tool),
    model = getString(Res.string.session_export_label_model),
    exportedAt = getString(Res.string.session_export_label_exported_at),
    thinking = getString(Res.string.session_export_thinking),
    attachments = getString(Res.string.session_export_attachments),
    noMessages = getString(Res.string.session_export_label_no_messages),
    unreadable = getString(Res.string.session_export_label_unreadable),
    imageAlt = getString(Res.string.session_export_label_image_alt),
    htmlLang = getString(Res.string.session_export_html_lang),
)
