package vn.edu.center.service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.text.Normalizer;
import java.text.NumberFormat;
import java.util.Locale;
import java.util.Map;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

@Component
public class ReceiptPdf {
    public byte[] preview(Map<String, Object> receipt) {
        try (var document = org.apache.pdfbox.Loader.loadPDF(create(receipt)); var output = new ByteArrayOutputStream()) {
            var image = new org.apache.pdfbox.rendering.PDFRenderer(document).renderImageWithDPI(0, 120);
            int lastContentRow = image.getHeight() - 1;
            while (lastContentRow > 0 && isBlankRow(image, lastContentRow)) lastContentRow--;
            int previewHeight = Math.min(image.getHeight(), lastContentRow + 70);
            javax.imageio.ImageIO.write(image.getSubimage(0, 0, image.getWidth(), previewHeight), "png", output);
            return output.toByteArray();
        } catch (IOException error) {
            throw new UncheckedIOException("Không thể xem trước biên lai", error);
        }
    }

    private boolean isBlankRow(java.awt.image.BufferedImage image, int row) {
        for (int x = 0; x < image.getWidth(); x++) {
            if ((image.getRGB(x, row) & 0xffffff) != 0xffffff) return false;
        }
        return true;
    }

    public byte[] create(Map<String, Object> receipt) {
        var format = NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN"));
        format.setMaximumFractionDigits(2);
        var lines = new String[] {
            "BIÊN LAI THU HỌC PHÍ",
            "Mã hóa đơn  HD" + receipt.get("invoiceNumber"),
            "Mã học viên  " + receipt.get("studentCode"),
            "Học viên  " + receipt.get("studentName"),
            "Khóa học  " + receipt.getOrDefault("courseName", "—"),
            "Học phí gốc  " + format.format(receipt.get("tuition")) + " đ",
            "Đã giảm  " + format.format(receipt.get("discount")) + " đ",
            "Thực thu  " + format.format(receipt.get("totalPaid")) + " đ",
            "Nhân viên thu  " + receipt.get("collectorName"),
            "Ngày giờ ghi nhận  " + receipt.get("paidAt")
        };
        try (var document = new PDDocument();
             var input = new ClassPathResource("fonts/NotoSans-Regular.ttf").getInputStream();
             var output = new ByteArrayOutputStream()) {
            var page = new PDPage(PDRectangle.A4);
            document.addPage(page);
            var font = PDType0Font.load(document, input);
            try (var stream = new PDPageContentStream(document, page)) {
                stream.beginText();
                stream.newLineAtOffset(48, 774);
                stream.setLeading(25);
                for (int i = 0; i < lines.length; i++) {
                    float size = i == 0 ? 22 : 12;
                    stream.setFont(font, size);
                    var row = new StringBuilder();
                    float width = 0;
                    for (int code : Normalizer.normalize(lines[i], Normalizer.Form.NFC).codePoints().toArray()) {
                        var character = Character.isISOControl(code) ? " " : Character.toString(code);
                        float nextWidth;
                        try {
                            nextWidth = font.getStringWidth(character) * size / 1000;
                        } catch (IllegalArgumentException unsupported) {
                            character = "?";
                            nextWidth = font.getStringWidth(character) * size / 1000;
                        }
                        if (width + nextWidth > 499) {
                            stream.showText(row.toString());
                            stream.newLine();
                            row.setLength(0);
                            width = 0;
                        }
                        row.append(character);
                        width += nextWidth;
                    }
                    stream.showText(row.toString());
                    stream.newLine();
                    if (i == 0) stream.newLine();
                }
                stream.endText();
            }
            document.save(output);
            return output.toByteArray();
        } catch (IOException error) {
            throw new UncheckedIOException("Không thể tạo biên lai PDF", error);
        }
    }
}
