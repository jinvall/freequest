package com.example.freequest.platform.android

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.example.freequest.core.model.ResourceItem
import com.example.freequest.core.model.SavedEntry
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ExportFormat(val label: String, val mimeType: String, val extension: String) {
    JSON("JSON", "application/json", "json"),
    CSV("CSV", "text/csv", "csv"),
    HTML("HTML Report", "text/html", "html"),
    PDF("PDF Ledger", "application/pdf", "pdf")
}

/**
 * Zero-permission exporter using Android Storage Access Framework (SAF) URIs.
 * Generates real JSON, CSV, HTML, and native PdfDocument exports.
 */
object ExportManager {

    fun writeExport(
        context: Context,
        uri: Uri,
        format: ExportFormat,
        items: List<ResourceItem>,
        savedMap: Map<String, SavedEntry>
    ): Result<Unit> = runCatching {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            when (format) {
                ExportFormat.JSON -> out.write(buildJson(items, savedMap).toByteArray(Charsets.UTF_8))
                ExportFormat.CSV -> out.write(buildCsv(items, savedMap).toByteArray(Charsets.UTF_8))
                ExportFormat.HTML -> out.write(buildHtml(items, savedMap).toByteArray(Charsets.UTF_8))
                ExportFormat.PDF -> writePdf(out, items, savedMap)
            }
        } ?: error("Could not open output stream for selected destination.")
    }

    private fun buildJson(items: List<ResourceItem>, savedMap: Map<String, SavedEntry>): String {
        val arr = JSONArray()
        items.forEach { r ->
            val s = savedMap[r.id]
            arr.put(JSONObject().apply {
                put("title", r.title)
                put("tier", r.tier.code)
                put("tierLabel", r.tier.label)
                put("qualifiesPrimary", r.qualifiesForPrimary)
                put("category", r.category.displayName)
                put("provider", r.provider)
                put("sourceWebsite", r.sourceWebsite)
                put("directClaimUrl", r.directClaimUrl)
                put("availability", r.availability.label)
                put("location", r.location)
                put("eligibilitySummary", r.eligibilitySummary)
                put("zeroCostScore", r.scores.zeroCostEligibility)
                put("credibilityScore", r.scores.sourceCredibility)
                put("compositeScore", r.scores.compositeScore)
                put("lastVerifiedAt", formatTime(r.lastVerifiedAtEpochMs))
                if (s != null) {
                    put("collection", s.collectionName)
                    put("status", s.status.label)
                    put("notes", s.notes)
                }
            })
        }
        return JSONObject().apply {
            put("app", "FreeQuest")
            put("exportedAt", formatTime(System.currentTimeMillis()))
            put("count", items.size)
            put("resources", arr)
        }.toString(2)
    }

    private fun buildCsv(items: List<ResourceItem>, savedMap: Map<String, SavedEntry>): String {
        fun esc(v: String): String = "\"${v.replace("\"", "\"\"")}\""
        val sb = StringBuilder()
        sb.appendLine("Title,Tier,QualifiesPrimary,Category,Provider,Domain,URL,Availability,CompositeScore,Summary,Collection,Status,Notes")
        items.forEach { r ->
            val s = savedMap[r.id]
            sb.appendLine(
                listOf(
                    r.title, r.tier.code, r.qualifiesForPrimary.toString(),
                    r.category.displayName, r.provider, r.sourceWebsite,
                    r.directClaimUrl, r.availability.label, r.scores.compositeScore.toString(),
                    r.eligibilitySummary, s?.collectionName.orEmpty(), s?.status?.label.orEmpty(),
                    s?.notes.orEmpty()
                ).joinToString(",") { esc(it) }
            )
        }
        return sb.toString()
    }

    private fun buildHtml(items: List<ResourceItem>, savedMap: Map<String, SavedEntry>): String {
        fun h(v: String): String = v
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
        val rows = items.joinToString("\n") { r ->
            val s = savedMap[r.id]
            """
            <tr>
              <td><strong>${h(r.title)}</strong><br/><small>${h(r.provider)} · ${h(r.sourceWebsite)}</small></td>
              <td>Tier ${h(r.tier.code)}<br/><small>${h(r.tier.label)}</small></td>
              <td>${h(r.eligibilitySummary)}</td>
              <td>${r.scores.compositeScore}/100</td>
              <td>${h(s?.status?.label ?: "—")}</td>
              <td><a href="${h(r.directClaimUrl)}">Open</a></td>
            </tr>
            """.trimIndent()
        }
        return """
            <!doctype html>
            <html lang="en"><head><meta charset="utf-8"/><title>FreeQuest Verified Ledger</title>
            <style>body{font-family:system-ui,sans-serif;background:#f6f7f5;color:#171d1a;padding:24px}
            table{width:100%;border-collapse:collapse;background:#fff}th,td{border:1px solid #d3dbd5;padding:10px;text-align:left;vertical-align:top}
            th{background:#135d43;color:#fff}</style></head>
            <body><h1>FreeQuest Verified Zero-Cost Ledger</h1>
            <p>Exported ${formatTime(System.currentTimeMillis())} · ${items.size} resources</p>
            <table><thead><tr><th>Resource</th><th>Tier</th><th>Eligibility</th><th>Score</th><th>Status</th><th>Link</th></tr></thead>
            <tbody>$rows</tbody></table></body></html>
        """.trimIndent()
    }

    private fun writePdf(out: OutputStream, items: List<ResourceItem>, savedMap: Map<String, SavedEntry>) {
        val doc = PdfDocument()
        val pageWidth = 612
        val pageHeight = 792
        val margin = 36f
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#135D43")
            textSize = 18f
            isFakeBoldText = true
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#171D1A")
            textSize = 10f
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#171D1A")
            textSize = 11f
            isFakeBoldText = true
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#505A55")
            textSize = 9f
        }

        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas
        var y = 48f

        canvas.drawText("FreeQuest — Verified Zero-Cost Ledger", margin, y, titlePaint)
        y += 18f
        canvas.drawText("Exported: ${formatTime(System.currentTimeMillis())} | Total: ${items.size}", margin, y, mutedPaint)
        y += 24f

        items.forEach { r ->
            if (y > pageHeight - 80f) {
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                y = 48f
            }
            val s = savedMap[r.id]
            canvas.drawText("[Tier ${r.tier.code}] ${r.title.take(72)}", margin, y, boldPaint)
            y += 14f
            canvas.drawText("${r.provider} · ${r.sourceWebsite} · Score ${r.scores.compositeScore}/100" +
                (if (s != null) " · ${s.status.label}" else ""), margin, y, mutedPaint)
            y += 13f
            canvas.drawText(r.eligibilitySummary.take(92), margin, y, bodyPaint)
            y += 12f
            canvas.drawText(r.directClaimUrl.take(90), margin, y, mutedPaint)
            y += 20f
        }

        doc.finishPage(page)
        doc.writeTo(out)
        doc.close()
    }

    private fun formatTime(epochMs: Long): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(epochMs))
}
