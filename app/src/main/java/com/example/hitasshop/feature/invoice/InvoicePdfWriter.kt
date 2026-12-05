package com.example.hitasshop.feature.invoice

import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.example.hitasshop.domain.model.SaleInvoice
import com.example.hitasshop.domain.model.UnitDef
import java.io.OutputStream

class InvoicePdfWriter {
    fun write(
        invoice: SaleInvoice,
        units: Map<String, List<UnitDef>>,
        out: OutputStream,
    ) {
        val doc = PdfDocument()
        val lines = InvoiceText.lines(invoice, units)
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val paint = Paint().apply { textSize = 14f }
        var y = 48f
        for (line in lines) {
            page.canvas.drawText(line, 36f, y, paint)
            y += 22f
        }
        doc.finishPage(page)
        doc.writeTo(out)
        doc.close()
    }
}
