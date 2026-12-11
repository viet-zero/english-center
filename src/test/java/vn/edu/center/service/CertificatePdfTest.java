package vn.edu.center.service;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.*;
import java.util.Map;
import javax.imageio.ImageIO;
import com.google.zxing.*;
import com.google.zxing.common.HybridBinarizer;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

class CertificatePdfTest {
    @Test
    void certificateUsesApprovedLayoutAndProgramScale() throws Exception {
        var pdf=new CertificatePdf();
        String token="7b952b6f-0a66-4edb-a56a-fc373da01cec";
        byte[] bytes=pdf.create("CC123","HV100006","Nguyễn Thị Ánh","Tiếng Anh giao tiếp cơ bản",
                "750","TOEIC_LR",java.time.LocalDate.of(2026,12,1),java.time.LocalDate.of(2026,12,8));
        try (var document=Loader.loadPDF(bytes)) {
            assertEquals(1,document.getNumberOfPages());
            String text=new PDFTextStripper().getText(document);
            assertTrue(text.contains("Nguyễn Thị Ánh"));
            assertTrue(text.contains("Tiếng Anh giao tiếp cơ bản"));
            assertTrue(text.contains("CC123"));
            assertTrue(text.contains("HV100006"));
            assertTrue(text.contains("01/12/2026"));
            assertTrue(text.contains("08/12/2026"));
            var image=new PDFRenderer(document).renderImageWithDPI(0,144);
            assertTrue(text.contains("750/990"));
            assertTrue(text.contains("Giám đốc trung tâm"));
            assertFalse(text.contains("QR"));
            assertFalse(document.getPage(0).getResources().getXObjectNames().iterator().hasNext());
            Files.write(Path.of("target/certificate-preview.pdf"),bytes);
            ImageIO.write(image,"PNG",Path.of("target/certificate-preview.png").toFile());
        }
    }
}
