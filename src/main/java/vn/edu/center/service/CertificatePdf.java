package vn.edu.center.service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.text.Normalizer;
import java.time.LocalDate;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

@Component
public class CertificatePdf {
    public byte[] create(String code, String studentCode, String name, String course,
            String score, String model, LocalDate completedAt, LocalDate issuedAt) {
        String scale = switch (model) { case "TOEIC_LR" -> "/990"; case "IELTS" -> "/9"; default -> "/10"; };
        var date = java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy");
        try (var document = new PDDocument();
                var input = new ClassPathResource("fonts/NotoSans-Regular.ttf").getInputStream();
                var output = new ByteArrayOutputStream()) {
            var page = new PDPage(new PDRectangle(PDRectangle.A4.getHeight(), PDRectangle.A4.getWidth()));
            document.addPage(page);
            var font = PDType0Font.load(document, input, true);
            try (var stream = new PDPageContentStream(document, page)) {
                float width = page.getMediaBox().getWidth();
                stream.setNonStrokingColor(new Color(255,252,244));
                stream.addRect(0,0,width,page.getMediaBox().getHeight());
                stream.fill();
                stream.setStrokingColor(new Color(123,29,49));
                stream.setLineWidth(2);
                stream.addRect(26, 26, width - 52, page.getMediaBox().getHeight() - 52);
                stream.stroke();
                stream.setStrokingColor(new Color(177,134,51));
                stream.addRect(33, 33, width - 66, page.getMediaBox().getHeight() - 66);
                stream.stroke();
                center(stream,font,"RED ENGLISH – TRUNG TÂM ANH NGỮ",16,522,width,new Color(123,29,49));
                center(stream, font, "GIẤY CHỨNG NHẬN HOÀN THÀNH KHÓA HỌC", 25, 464, width, new Color(123,29,49));
                center(stream, font, "CERTIFICATE OF COMPLETION", 13, 442, width, new Color(132,92,35));
                center(stream, font, "Chứng nhận học viên", 14, 418, width, Color.DARK_GRAY);
                center(stream, font, name, 27, 370, width, new Color(123,29,49));
                center(stream, font, "Đã hoàn thành đầy đủ các học phần của khóa", 14, 332, width, Color.DARK_GRAY);
                center(stream, font, course, 22, 294, width, Color.DARK_GRAY);
                center(stream, font, "Kết quả đánh giá nội bộ Red English  ·  " + score + scale, 14, 253, width, Color.DARK_GRAY);
                text(stream,font,"Mã học viên   " + studentCode,12,65,172,Color.DARK_GRAY);
                text(stream,font,"Mã giấy chứng nhận   " + code,12,65,149,Color.DARK_GRAY);
                text(stream,font,"Ngày hoàn thành   " + date.format(completedAt),12,65,126,Color.DARK_GRAY);
                text(stream,font,"Ngày cấp   " + date.format(issuedAt),12,65,103,Color.DARK_GRAY);
                text(stream,font,"ĐẠI DIỆN TRUNG TÂM",14,553,175,new Color(123,29,49));
                text(stream,font,"Giám đốc trung tâm",12,564,151,Color.DARK_GRAY);
                stream.moveTo(540,82);
                stream.lineTo(730,82);
                stream.stroke();
            }
            document.save(output);
            return output.toByteArray();
        } catch (IOException error) {
            throw new IllegalStateException("Không tạo được chứng chỉ PDF.", error);
        }
    }

    private void center(PDPageContentStream stream, PDType0Font font, String text, float size,
            float y, float width, Color color) throws IOException {
        text = clean(text);
        float length = font.getStringWidth(text) / 1000;
        size = Math.min(size, (width - 120) / Math.max(length, 1));
        text(stream,font,text,size,(width - length * size) / 2,y,color);
    }

    private void text(PDPageContentStream stream, PDType0Font font, String text, float size,
            float x, float y, Color color) throws IOException {
        stream.beginText();
        stream.setFont(font,size);
        stream.setNonStrokingColor(color);
        stream.newLineAtOffset(x,y);
        stream.showText(clean(text));
        stream.endText();
    }

    private String clean(String text) {
        return Normalizer.normalize(text,Normalizer.Form.NFC).replaceAll("\\p{Cntrl}", " ");
    }
}
