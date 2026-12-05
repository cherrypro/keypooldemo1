package com.example.keyvault

import android.app.assist.AssistStructure
import android.os.CancellationSignal
import android.service.autofill.*
import android.view.autofill.AutofillValue
import android.widget.RemoteViews

class VaultAutofillService : AutofillService() {
    override fun onFillRequest(request: FillRequest, cancellationSignal: CancellationSignal, callback: FillCallback) {
        val key = VaultStore.sessionKey
        if (key == null) { callback.onSuccess(null); return }
        try {
            val context = request.fillContexts.last().structure
            val fields = ArrayList<Pair<android.view.autofill.AutofillId, String>>()
            var webDomain: String? = null
            fun walk(node: AssistStructure.ViewNode) {
                if (!node.webDomain.isNullOrBlank()) webDomain = node.webDomain
                val hints = node.autofillHints?.toList() ?: emptyList()
                if (node.autofillId != null && hints.any { it in listOf("username", "emailAddress", "password", "newPassword") }) {
                    fields.add(node.autofillId!! to hints.first { it in listOf("username", "emailAddress", "password", "newPassword") })
                }
                for (i in 0 until node.childCount) walk(node.getChildAt(i))
            }
            for (i in 0 until context.windowNodeCount) walk(context.getWindowNodeAt(i).rootViewNode)
            val userField = fields.firstOrNull { it.second in listOf("username", "emailAddress") }?.first
            val passField = fields.firstOrNull { it.second in listOf("password", "newPassword") }?.first
            if (userField == null && passField == null) { callback.onSuccess(null); return }
            val pkg = context.activityComponent?.packageName.orEmpty()
            val target = (webDomain ?: pkg).lowercase()
            val candidates = VaultStore.readUnlocked(this).filter { c ->
                val site = c.site.lowercase().replace("https://", "").replace("http://", "").removePrefix("www.")
                site.isNotBlank() && (target.contains(site) || site.contains(target))
            }.take(5)
            if (candidates.isEmpty()) { callback.onSuccess(null); return }
            val response = FillResponse.Builder()
            candidates.forEach { credential ->
                val label = credential.site
                val presentation = RemoteViews(packageName, R.layout.autofill_suggestion).apply { setTextViewText(R.id.suggestion_text, "$label · ${credential.username}") }
                val dataset = Dataset.Builder(presentation)
                if (userField != null) dataset.setValue(userField, AutofillValue.forText(credential.username), presentation)
                if (passField != null) dataset.setValue(passField, AutofillValue.forText(credential.password), presentation)
                response.addDataset(dataset.build())
            }
            callback.onSuccess(response.build())
        } catch (_: Exception) { callback.onSuccess(null) }
    }
    override fun onSaveRequest(request: SaveRequest, callback: SaveCallback) { callback.onSuccess() }
}
