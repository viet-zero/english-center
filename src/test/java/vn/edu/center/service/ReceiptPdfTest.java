package vn.edu.center.service;

import static org.junit.jupiter.api.Assertions.*;
import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import javax.imageio.ImageIO;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

class ReceiptPdfTest {
    @Test
    void receiptPdfAndPreviewUseTheSameVietnameseDocument() throws Exception {
        var receipt=new ReceiptPdf();
        var details=Map.<String,Object>ofEntries(
                Map.entry("invoiceNumber",1L),Map.entry("studentCode","HV100006"),
                Map.entry("studentName","Loan Nguyễn"),Map.entry("studentPhone","0901234567"),
                Map.entry("enrollmentId","ENROLLMENT-001"),Map.entry("courseName","Luyện thi TOEIC"),
                Map.entry("couponCode","TOEIC10"),Map.entry("tuition",3000000),Map.entry("discount",100000),
                Map.entry("totalDue",2900000),Map.entry("totalPaid",2900000),Map.entry("balance",0),
                Map.entry("paymentMethod","CASH"),Map.entry("preferredShift","AFTERNOON"),
                Map.entry("preferredDays","2,4,6"),Map.entry("transactionCode","THU-001"),
                Map.entry("collectorName","Kế toán"),Map.entry("paidAt","2026-12-08 10:30:00"));
        byte[] pdf=receipt.create(details);
        byte[] preview=receipt.preview(details);
        try (var document=Loader.loadPDF(pdf)) {
            assertEquals(1,document.getNumberOfPages());
            var text=new PDFTextStripper().getText(document);
            assertTrue(text.contains("RED ENGLISH"));
            assertTrue(text.contains("HD01"));
            assertTrue(text.contains("HV100006"));
            assertTrue(text.contains("0901234567"));
            assertTrue(text.contains("ENROLLMENT-001"));
            assertTrue(text.contains("Luyện thi TOEIC"));
            assertTrue(text.contains("Ca chiều"));
            assertTrue(text.contains("Thứ 2 – 4 – 6"));
            assertTrue(text.contains("Tiền mặt"));
            assertTrue(text.contains("TOEIC10"));
            assertTrue(text.contains("2.900.000 đ"));
        }
        var image=ImageIO.read(new ByteArrayInputStream(preview));
        assertNotNull(image);
        assertTrue(image.getWidth()>600);
        assertTrue(image.getHeight()>700);
        Files.write(Path.of("target/receipt-preview.png"),preview);
    }
}
