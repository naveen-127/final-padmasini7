package com.padmasiniAdmin.padmasiniAdmin_1.service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.Image;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.padmasiniAdmin.padmasiniAdmin_1.model.PaymentRequest;

/**
 * Builds the invoice PDF. Logo is read from the backend classpath:
 *   src/main/resources/invoice/logo.png
 * The amount the client paid is treated as GST-inclusive and split into base + CGST + SGST.
 * Set app.gst.percent=0 to print a plain receipt with no tax rows.
 */
@Service
public class InvoicePdfService {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    @Value("${app.company.name:Padmasini Innovations Pvt. Ltd.}")
    private String companyName;

    @Value("${app.company.address:}")
    private String companyAddress;      // lines separated by |

    @Value("${app.company.state:Tamil Nadu}")
    private String placeOfSupply;

    @Value("${app.gst.percent:18}")
    private int gstPercent;

    public byte[] generate(PaymentRequest p, long paidBeforePaise) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4, 40, 40, 40, 40);
        PdfWriter.getInstance(doc, out);
        doc.open();

        Font title = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 20);
        Font bold = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10);
        Font normal = FontFactory.getFont(FontFactory.HELVETICA, 10);
        Font grey = FontFactory.getFont(FontFactory.HELVETICA, 9, Font.NORMAL, Color.GRAY);

        // ── Header: logo (left) + title (right) ────────────────────────────
        PdfPTable head = new PdfPTable(new float[] { 1f, 1f });
        head.setWidthPercentage(100);

        PdfPCell logoCell = plain();
        try (InputStream is = new ClassPathResource("invoice/logo.png").getInputStream()) {
            Image logo = Image.getInstance(is.readAllBytes());
            logo.scaleToFit(130, 70);
            logoCell.addElement(logo);
        } catch (Exception e) {
            logoCell.addElement(new Paragraph(companyName, bold));   // logo missing -> company name
        }
        head.addCell(logoCell);

        PdfPCell titleCell = plain();
        Paragraph t = new Paragraph("Payment Invoice", title);
        t.setAlignment(Element.ALIGN_RIGHT);
        titleCell.addElement(t);
        head.addCell(titleCell);
        doc.add(head);
        doc.add(gap(14));

        // ── Company address (left) + invoice meta (right) ──────────────────
        PdfPTable info = new PdfPTable(new float[] { 1f, 1f });
        info.setWidthPercentage(100);

        PdfPCell left = plain();
        left.addElement(new Paragraph(companyName, bold));
        for (String line : companyAddress.split("\\|")) {
            if (!line.isBlank()) left.addElement(new Paragraph(line.trim(), normal));
        }
        info.addCell(left);

        String method = p.paymentMethod == null || p.paymentMethod.isBlank()
                ? "Online" : p.paymentMethod.toUpperCase();
        PdfPCell right = plain();
        right.addElement(meta("Invoice No:", p.invoiceNo, bold, normal));
        right.addElement(meta("Payment Date:", LocalDate.ofInstant(p.paidAt, IST).toString(), bold, normal));
        right.addElement(meta("Transaction ID:", p.paymentId, bold, normal));
        right.addElement(meta("Payment Method:", "Razorpay / " + method, bold, normal));
        right.addElement(meta("Place of Supply:", placeOfSupply, bold, normal));
        info.addCell(right);
        doc.add(info);
        doc.add(gap(18));

        // ── Invoice to ─────────────────────────────────────────────────────
        doc.add(new Paragraph("Invoice To:", bold));
        doc.add(new Paragraph(p.customerName, normal));
        if (p.mobile != null && !p.mobile.isBlank()) doc.add(new Paragraph("Mobile: " + p.mobile, normal));
        doc.add(new Paragraph("Email: " + p.email, normal));
        doc.add(gap(24));

        // ── Items ──────────────────────────────────────────────────────────
        BigDecimal total = BigDecimal.valueOf(p.amountPaise).movePointLeft(2);
        BigDecimal base = total;
        BigDecimal cgst = BigDecimal.ZERO;
        BigDecimal sgst = BigDecimal.ZERO;
        if (gstPercent > 0) {
            BigDecimal hundred = BigDecimal.valueOf(100);
            base = total.multiply(hundred)
                    .divide(hundred.add(BigDecimal.valueOf(gstPercent)), 2, RoundingMode.HALF_UP);
            BigDecimal tax = total.subtract(base);
            cgst = tax.divide(BigDecimal.valueOf(2), 2, RoundingMode.DOWN);
            sgst = tax.subtract(cgst);
        }
        String half = BigDecimal.valueOf(gstPercent).divide(BigDecimal.valueOf(2)).stripTrailingZeros().toPlainString();

        Color headBg = new Color(238, 238, 238);
        PdfPTable items = new PdfPTable(new float[] { 4f, 1.4f });
        items.setWidthPercentage(100);
        int hb = Rectangle.TOP | Rectangle.BOTTOM;
        items.addCell(cell("Description", bold, Element.ALIGN_LEFT, hb, headBg));
        items.addCell(cell("Amount", bold, Element.ALIGN_RIGHT, hb, headBg));

        items.addCell(cell("Plan Subscription - " + p.planName + " (" + p.period + ")", normal,
                Element.ALIGN_LEFT, Rectangle.NO_BORDER, null));
        items.addCell(cell("Rs. " + money(base), normal, Element.ALIGN_RIGHT, Rectangle.NO_BORDER, null));

        if (gstPercent > 0) {
            items.addCell(cell("CGST (" + half + "%)", normal, Element.ALIGN_LEFT, Rectangle.NO_BORDER, null));
            items.addCell(cell("Rs. " + money(cgst), normal, Element.ALIGN_RIGHT, Rectangle.NO_BORDER, null));
            items.addCell(cell("SGST (" + half + "%)", normal, Element.ALIGN_LEFT, Rectangle.NO_BORDER, null));
            items.addCell(cell("Rs. " + money(sgst), normal, Element.ALIGN_RIGHT, Rectangle.NO_BORDER, null));
        }

        items.addCell(cell(gstPercent > 0 ? "Total Paid (Inc. GST)" : "Total Paid", bold,
                Element.ALIGN_RIGHT, Rectangle.TOP, null));
        items.addCell(cell("Rs. " + money(total), bold, Element.ALIGN_RIGHT, Rectangle.TOP, null));
        doc.add(items);

        // ── Plan payment summary: total plan, paid, balance due ─────────────
        if (p.planTotalPaise > 0) {
            BigDecimal planTotal = BigDecimal.valueOf(p.planTotalPaise).movePointLeft(2);
            BigDecimal before = BigDecimal.valueOf(paidBeforePaise).movePointLeft(2);
            BigDecimal due = planTotal.subtract(before).subtract(total).max(BigDecimal.ZERO);

            doc.add(gap(18));
            doc.add(new Paragraph("Plan Payment Summary", bold));

            PdfPTable sum = new PdfPTable(new float[] { 4f, 1.4f });
            sum.setWidthPercentage(100);
            int line = Rectangle.BOTTOM;
            sum.addCell(cell("Total plan amount (Inc. GST)", normal, Element.ALIGN_LEFT, line, null));
            sum.addCell(cell("Rs. " + money(planTotal), normal, Element.ALIGN_RIGHT, line, null));
            if (before.signum() > 0) {
                sum.addCell(cell("Previously paid", normal, Element.ALIGN_LEFT, line, null));
                sum.addCell(cell("Rs. " + money(before), normal, Element.ALIGN_RIGHT, line, null));
            }
            sum.addCell(cell("Paid with this invoice", normal, Element.ALIGN_LEFT, line, null));
            sum.addCell(cell("Rs. " + money(total), normal, Element.ALIGN_RIGHT, line, null));
            sum.addCell(cell(due.signum() > 0 ? "Balance due" : "Balance due (plan fully paid)", bold,
                    Element.ALIGN_LEFT, Rectangle.NO_BORDER, headBg));
            sum.addCell(cell("Rs. " + money(due), bold, Element.ALIGN_RIGHT, Rectangle.NO_BORDER, headBg));
            doc.add(sum);
        }

        // ── Footer ─────────────────────────────────────────────────────────
        doc.add(gap(40));
        Paragraph foot = new Paragraph(
                "This is a computer-generated receipt and does not require a physical signature.", grey);
        foot.setAlignment(Element.ALIGN_CENTER);
        doc.add(foot);

        doc.close();
        return out.toByteArray();
    }

    // ── helpers ────────────────────────────────────────────────────────────
    private static String money(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private static PdfPCell plain() {
        PdfPCell c = new PdfPCell();
        c.setBorder(Rectangle.NO_BORDER);
        return c;
    }

    private static PdfPCell cell(String text, Font f, int align, int border, Color bg) {
        PdfPCell c = new PdfPCell(new Phrase(text, f));
        c.setHorizontalAlignment(align);
        c.setBorder(border);
        c.setPadding(8);
        if (bg != null) c.setBackgroundColor(bg);
        return c;
    }

    private static Paragraph meta(String key, String value, Font kf, Font vf) {
        Paragraph para = new Paragraph();
        para.add(new Chunk(key + " ", kf));
        para.add(new Chunk(value == null ? "-" : value, vf));
        para.setAlignment(Element.ALIGN_RIGHT);
        return para;
    }

    private static Paragraph gap(float height) {
        Paragraph p = new Paragraph(" ");
        p.setLeading(height);
        return p;
    }
}