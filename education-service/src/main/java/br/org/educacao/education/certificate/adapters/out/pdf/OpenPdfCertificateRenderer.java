package br.org.educacao.education.certificate.adapters.out.pdf;

import br.org.educacao.education.certificate.application.port.out.CertificatePdfRenderer;
import br.org.educacao.education.certificate.domain.model.Certificate;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import org.openpdf.text.Document;
import org.openpdf.text.Font;
import org.openpdf.text.FontFactory;
import org.openpdf.text.Image;
import org.openpdf.text.PageSize;
import org.openpdf.text.Paragraph;
import org.openpdf.text.pdf.PdfWriter;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import org.springframework.stereotype.Component;

/** Gera o PDF real do certificado no servidor, com QR para a verificação pública. */
@Component
public class OpenPdfCertificateRenderer implements CertificatePdfRenderer {

    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("dd/MM/yyyy").withZone(ZoneOffset.UTC);

    @Override
    public byte[] render(Certificate certificate, String courseTitle, String verificationUrl) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            Document document = new Document(PageSize.A4);
            PdfWriter.getInstance(document, out);
            document.open();
            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 26);
            Font bodyFont = FontFactory.getFont(FontFactory.HELVETICA, 14);
            Font smallFont = FontFactory.getFont(FontFactory.HELVETICA, 10);
            document.add(new Paragraph("Certificado de Conclusão", titleFont));
            document.add(new Paragraph(" "));
            document.add(new Paragraph(
                    "Este certificado confirma a conclusão do curso:", bodyFont));
            document.add(new Paragraph(courseTitle == null ? "" : courseTitle,
                    FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18)));
            document.add(new Paragraph(" "));
            document.add(new Paragraph(
                    "Concluído em " + DATE.format(certificate.issuedAt()), bodyFont));
            document.add(new Paragraph(
                    "Código de verificação: " + certificate.code(), bodyFont));
            document.add(new Paragraph(" "));
            document.add(new Paragraph(
                    "Verifique a autenticidade em: " + verificationUrl, smallFont));
            document.add(new Paragraph(" "));
            Image qr = Image.getInstance(toQrImage(verificationUrl), Color.WHITE);
            qr.scaleToFit(140, 140);
            document.add(qr);
            document.add(new Paragraph(" "));
            document.add(new Paragraph(
                    "LearningJ — plataforma educacional aberta", smallFont));
            document.close();
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("falha ao gerar PDF do certificado", e);
        }
    }

    static BufferedImage toQrImage(String content) throws WriterException {
        BitMatrix matrix = new QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 240, 240);
        BufferedImage image = new BufferedImage(matrix.getWidth(), matrix.getHeight(),
                BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < matrix.getWidth(); x++) {
            for (int y = 0; y < matrix.getHeight(); y++) {
                image.setRGB(x, y, matrix.get(x, y) ? Color.BLACK.getRGB()
                        : Color.WHITE.getRGB());
            }
        }
        return image;
    }
}
