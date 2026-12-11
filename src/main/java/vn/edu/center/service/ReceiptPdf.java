package vn.edu.center.service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.text.NumberFormat;
import java.text.Normalizer;
import java.util.Locale;
import java.util.Map;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

@Component
public class ReceiptPdf {
    private static final Color RED = new Color(163, 29, 43);
    private static final Color INK = new Color(47, 43, 44);
    private static final Color MUTED = new Color(105, 98, 99);
    private static final Color PALE = new Color(252, 238, 239);

    public byte[] preview(Map<String, Object> receipt) {
        try (var document = org.apache.pdfbox.Loader.loadPDF(create(receipt)); var output = new ByteArrayOutputStream()) {
            var image = new org.apache.pdfbox.rendering.PDFRenderer(document).renderImageWithDPI(0, 120);
            javax.imageio.ImageIO.write(image, "png", output);
            return output.toByteArray();
        } catch (IOException error) {
            throw new UncheckedIOException("Không thể xem trước biên lai", error);
        }
    }

    public byte[] create(Map<String, Object> receipt) {
        try (var document = new PDDocument();
             var input = new ClassPathResource("fonts/NotoSans-Regular.ttf").getInputStream();
             var logoInput = new ClassPathResource("brand/red-english-logo.png").getInputStream();
             var output = new ByteArrayOutputStream()) {
            var page = new PDPage(PDRectangle.A4);
            document.addPage(page);
            var font = PDType0Font.load(document, input);
            var logo=org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory.createFromImage(document,javax.imageio.ImageIO.read(logoInput));
            try (var stream = new PDPageContentStream(document, page)) {
                float left = 48, right = 547, width = right - left;
                fill(stream, RED, left, 748, width, 44);
                stream.drawImage(logo,left+12,757,26,26);
                text(stream, font, "RED ENGLISH  ·  TRUNG TÂM ANH NGỮ", left + 48, 765, 15, Color.WHITE);
                text(stream, font, InvoiceCode.format((Number) receipt.get("invoiceNumber")), right - 95, 765, 13, Color.WHITE);
                text(stream, font, "BIÊN LAI THU HỌC PHÍ", left, 706, 20, RED);
                text(stream, font, "Ngày ghi nhận: " + value(receipt.get("paidAt")), left, 683, 10, MUTED);
                line(stream, left, 670, right, 670, new Color(226, 214, 215), 1);

                float y = 644;
                y = detail(stream, font, left, y, "Mã học viên", value(receipt.get("studentCode")));
                y = detail(stream, font, left, y, "Họ và tên", value(receipt.get("studentName")));
                y = detail(stream, font, left, y, "Liên hệ", value(receipt.get("studentPhone")));
                y = detail(stream, font, left, y, "Mã đăng ký", value(receipt.get("enrollmentId")));
                y = detail(stream, font, left, y, "Khóa học", value(receipt.get("courseName")));
                y = detail(stream, font, left, y, "Ca học", shift(value(receipt.get("preferredShift"))));
                y = detail(stream, font, left, y, "Lịch học", days(value(receipt.get("preferredDays"))));
                y = detail(stream, font, left, y, "Phương thức", method(value(receipt.get("paymentMethod"))));
                y = detail(stream, font, left, y, "Mã giao dịch", value(receipt.get("transactionCode")));

                float boxTop = y - 3, boxHeight = 174;
                fill(stream, PALE, left, boxTop - boxHeight, width, boxHeight);
                text(stream, font, "CHI TIẾT HỌC PHÍ", left + 16, boxTop - 20, 10, MUTED);
                amount(stream, font, left + 16, boxTop - 40, width - 32, "Học phí gốc", money(receipt.get("tuition")), 10, INK);
                amount(stream, font, left + 16, boxTop - 59, width - 32, "Giảm giá", money(receipt.get("discount")), 10, INK);
                amount(stream, font, left + 16, boxTop - 78, width - 32, "Mã giảm giá",
                        receipt.get("couponCode")==null ? "Không áp dụng" : value(receipt.get("couponCode")), 10, INK);
                amount(stream, font, left + 16, boxTop - 97, width - 32, "Tổng phải thanh toán", money(receipt.get("totalDue")), 10, INK);
                line(stream, left + 16, boxTop - 108, right - 16, boxTop - 108, new Color(230, 207, 209), 1);
                amount(stream, font, left + 16, boxTop - 130, width - 32, "TỔNG THỰC THU", money(receipt.get("totalPaid")), 14, RED);
                amount(stream, font, left + 16, boxTop - 151, width - 32, "Còn phải thanh toán", money(receipt.get("balance")), 10, INK);

                float signatureY=boxTop-boxHeight-28;
                text(stream, font, "Người nộp tiền", left, signatureY, 10, MUTED);
                text(stream, font, value(receipt.get("studentName")), left, signatureY-17, 11, INK);
                text(stream, font, "Người thu tiền", right - 190, signatureY, 10, MUTED);
                text(stream, font, value(receipt.get("collectorName")), right - 190, signatureY-17, 11, INK);
                line(stream, left, signatureY-29, left + 180, signatureY-29, new Color(190, 181, 182), 1);
                line(stream, right - 190, signatureY-29, right, signatureY-29, new Color(190, 181, 182), 1);
                text(stream, font, "Cảm ơn bạn đã lựa chọn Red English.", left, signatureY-60, 11, RED);
                text(stream, font, "Biên lai được tạo từ hệ thống Red English.", left, signatureY-80, 9, MUTED);
            }
            document.save(output);
            return output.toByteArray();
        } catch (IOException error) {
            throw new UncheckedIOException("Không thể tạo biên lai PDF", error);
        }
    }

    private float detail(PDPageContentStream stream, PDType0Font font, float left, float y, String label, String value) throws IOException {
        text(stream, font, label, left, y, 10, MUTED);
        String content=safe(value);
        float maxWidth=PDRectangle.A4.getWidth() - 96 - 165;
        var line=new StringBuilder();
        for (int code:content.codePoints().toArray()) {
            String character=Character.toString(code);
            String candidate=line.toString()+character;
            if (!line.isEmpty() && font.getStringWidth(candidate)*11/1000>maxWidth) {
                text(stream,font,line.toString(),left+150,y,11,INK);
                y-=14;
                line.setLength(0);
            }
            line.append(character);
        }
        text(stream, font, line.toString(), left + 150, y, 11, INK);
        return y - 24;
    }

    private void amount(PDPageContentStream stream, PDType0Font font, float x, float y, float width,
            String label, String value, float size, Color color) throws IOException {
        text(stream, font, label, x, y, size, color);
        float textWidth = font.getStringWidth(safe(value)) * size / 1000;
        text(stream, font, value, x + width - textWidth, y, size, color);
    }

    private void text(PDPageContentStream stream, PDType0Font font, String content, float x, float y,
            float size, Color color) throws IOException {
        stream.beginText();
        stream.setNonStrokingColor(color);
        stream.setFont(font, size);
        stream.newLineAtOffset(x, y);
        stream.showText(safe(content));
        stream.endText();
    }

    private void fill(PDPageContentStream stream, Color color, float x, float y, float width, float height) throws IOException {
        stream.setNonStrokingColor(color);
        stream.addRect(x, y, width, height);
        stream.fill();
    }

    private void line(PDPageContentStream stream, float x1, float y1, float x2, float y2, Color color, float thickness) throws IOException {
        stream.setStrokingColor(color);
        stream.setLineWidth(thickness);
        stream.moveTo(x1, y1);
        stream.lineTo(x2, y2);
        stream.stroke();
    }

    private String money(Object value) {
        if (value == null) return "0 đ";
        var format = NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN"));
        format.setMaximumFractionDigits(0);
        return format.format(value instanceof Number number ? number : new java.math.BigDecimal(value.toString())) + " đ";
    }

    private String shift(String value) {
        return switch (value) { case "MORNING" -> "Ca sáng"; case "AFTERNOON" -> "Ca chiều"; case "EVENING" -> "Ca tối"; default -> value; };
    }

    private String method(String value) {
        return switch (value) { case "CASH" -> "Tiền mặt"; case "BANK_TRANSFER" -> "Chuyển khoản"; default -> value; };
    }

    private String days(String value) {
        if (value == null || value.isBlank()) return "—";
        return switch (value) {
            case "2,4,6" -> "Thứ 2 – 4 – 6";
            case "3,5,7" -> "Thứ 3 – 5 – 7";
            case "2,3,4,5,6,7,8" -> "Cả tuần (Thứ 2 – Chủ nhật)";
            default -> value;
        };
    }

    private String value(Object value) { return value == null || value.toString().isBlank() ? "—" : value.toString(); }
    private String safe(String value) { return Normalizer.normalize(value == null ? "—" : value, Normalizer.Form.NFC); }
}
