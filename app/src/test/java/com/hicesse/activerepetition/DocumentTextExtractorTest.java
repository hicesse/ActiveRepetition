package com.hicesse.activerepetition.domain;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.zip.Deflater;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class DocumentTextExtractorTest {

    @Test
    public void extractPlainTxtStripsBomAndTruncates() {
        byte[] content = ("\uFEFFSpaced repetition boosts recall.\nLine 2 here.")
                .getBytes(StandardCharsets.UTF_8);
        DocumentTextExtractor.ExtractionResult res = DocumentTextExtractor.extract(
                new ByteArrayInputStream(content),
                "lecture.txt",
                "text/plain",
                17
        );
        assertTrue(res.isSuccess());
        assertEquals(DocumentTextExtractor.FileKind.TXT, res.getFileKind());
        assertTrue(res.isTruncated());
        assertEquals("Spaced repetition", res.getText());
    }

    @Test
    public void extractMarkdownPreservesHeadingsAndLists() {
        String md = "# Neural Nets\n- Backpropagation\n- Gradient Descent";
        DocumentTextExtractor.ExtractionResult res = DocumentTextExtractor.extract(
                new ByteArrayInputStream(md.getBytes(StandardCharsets.UTF_8)),
                "notes.md",
                "text/markdown",
                4000
        );
        assertTrue(res.isSuccess());
        assertEquals(DocumentTextExtractor.FileKind.MARKDOWN, res.getFileKind());
        assertFalse(res.isTruncated());
        assertTrue(res.getText().contains("# Neural Nets"));
        assertTrue(res.getText().contains("- Backpropagation"));
    }

    @Test
    public void rejectBinarySpoofedAsTxtWithInvalidSignature() {
        byte[] fakePng = new byte[] {
                (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x01, 0x02
        };
        assertEquals(
                DocumentTextExtractor.FileKind.UNSUPPORTED,
                DocumentTextExtractor.detectKind("notes.txt", "text/plain", fakePng)
        );
        DocumentTextExtractor.ExtractionResult res = DocumentTextExtractor.extract(
                new ByteArrayInputStream(fakePng),
                "notes.txt",
                "text/plain",
                4000
        );
        assertFalse(res.isSuccess());
        assertEquals(DocumentTextExtractor.ErrorCode.INVALID_FILE_SIGNATURE, res.getErrorCode());
    }

    @Test
    public void rejectOversizedFileBeyondTenMib() {
        byte[] oversized = new byte[DocumentTextExtractor.MAX_RAW_FILE_BYTES + 16];
        for (int i = 0; i < oversized.length; i++) {
            oversized[i] = 'a';
        }
        DocumentTextExtractor.ExtractionResult res = DocumentTextExtractor.extract(
                new ByteArrayInputStream(oversized),
                "huge.txt",
                "text/plain",
                4000
        );
        assertFalse(res.isSuccess());
        assertEquals(DocumentTextExtractor.ErrorCode.FILE_TOO_LARGE, res.getErrorCode());
    }

    @Test
    public void extractDocxDecodesEntitiesAndIgnoresTraversalEntries() throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(baos)) {
            zos.putNextEntry(new ZipEntry("../evil.xml"));
            zos.write("<w:t>SECRET_TRAP</w:t>".getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();

            zos.putNextEntry(new ZipEntry("word/document.xml"));
            String xml = "<w:document><w:body>"
                    + "<w:p><w:r><w:t>OS &amp; Threads</w:t></w:r></w:p>"
                    + "<w:p><w:r><w:t>Mutex &lt; Semaphore</w:t></w:r></w:p>"
                    + "</w:body></w:document>";
            zos.write(xml.getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
        }

        DocumentTextExtractor.ExtractionResult res = DocumentTextExtractor.extract(
                new ByteArrayInputStream(baos.toByteArray()),
                "lecture1.docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                4000
        );
        assertTrue(res.isSuccess());
        assertEquals(DocumentTextExtractor.FileKind.DOCX, res.getFileKind());
        assertFalse(res.getText().contains("SECRET_TRAP"));
        assertTrue(res.getText().contains("OS & Threads"));
        assertTrue(res.getText().contains("Mutex < Semaphore"));
    }

    @Test
    public void extractPptxSortsSlidesNumerically() throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(baos)) {
            zos.putNextEntry(new ZipEntry("ppt/slides/slide10.xml"));
            zos.write("<p:sld><a:t>Summary Slide Ten</a:t></p:sld>".getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();

            zos.putNextEntry(new ZipEntry("ppt/slides/slide2.xml"));
            zos.write("<p:sld><a:t>Slide Two Body</a:t></p:sld>".getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();

            zos.putNextEntry(new ZipEntry("ppt/slides/slide1.xml"));
            zos.write("<p:sld><a:t>Intro Slide One</a:t></p:sld>".getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
        }

        DocumentTextExtractor.ExtractionResult res = DocumentTextExtractor.extract(
                new ByteArrayInputStream(baos.toByteArray()),
                "slides.pptx",
                "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                4000
        );
        assertTrue(res.isSuccess());
        assertEquals(DocumentTextExtractor.FileKind.PPTX, res.getFileKind());
        int idx1 = res.getText().indexOf("Slide 1:");
        int idx2 = res.getText().indexOf("Slide 2:");
        int idx10 = res.getText().indexOf("Slide 10:");
        assertTrue(idx1 >= 0 && idx2 > idx1 && idx10 > idx2);
    }

    @Test
    public void rejectZipBombInDocxWithUnsafeArchive() throws IOException {
        byte[] massive = new byte[DocumentTextExtractor.MAX_INFLATED_BYTES_PER_ENTRY + 65536];
        for (int i = 0; i < massive.length; i++) {
            massive[i] = 'A';
        }
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(baos)) {
            zos.putNextEntry(new ZipEntry("word/document.xml"));
            zos.write(massive);
            zos.closeEntry();
        }

        DocumentTextExtractor.ExtractionResult res = DocumentTextExtractor.extract(
                new ByteArrayInputStream(baos.toByteArray()),
                "bomb.docx",
                null,
                4000
        );
        assertFalse(res.isSuccess());
        assertEquals(DocumentTextExtractor.ErrorCode.UNSAFE_ARCHIVE, res.getErrorCode());
    }

    @Test
    public void ignoreXmlExternalEntitiesInDocx() throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(baos)) {
            zos.putNextEntry(new ZipEntry("word/document.xml"));
            String xxeXml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                    + "<!DOCTYPE foo [<!ENTITY xxe SYSTEM \"file:///etc/passwd\">]>"
                    + "<w:document><w:body><w:p><w:r><w:t>Safe Content &xxe;</w:t></w:r></w:p>"
                    + "</w:body></w:document>";
            zos.write(xxeXml.getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
        }

        DocumentTextExtractor.ExtractionResult res = DocumentTextExtractor.extract(
                new ByteArrayInputStream(baos.toByteArray()),
                "xxe.docx",
                null,
                4000
        );
        assertTrue(res.isSuccess());
        assertTrue(res.getText().contains("Safe Content"));
        assertFalse(res.getText().contains("root:"));
    }

    @Test
    public void extractFlateDecodedAndPlainPdfText() throws IOException {
        String contentStream = "BT (Hello World) Tj /F1 12 Tf [(Active) -260 (Repetition)] TJ ET";
        byte[] compressed = deflate(contentStream.getBytes(StandardCharsets.ISO_8859_1));

        ByteArrayOutputStream pdf = new ByteArrayOutputStream();
        pdf.write("%PDF-1.4\n1 0 obj << /Filter /FlateDecode >>\nstream\n".getBytes(StandardCharsets.ISO_8859_1));
        pdf.write(compressed);
        pdf.write("\nendstream\nendobj\n%%EOF".getBytes(StandardCharsets.ISO_8859_1));

        DocumentTextExtractor.ExtractionResult res = DocumentTextExtractor.extract(
                new ByteArrayInputStream(pdf.toByteArray()),
                "notes.pdf",
                "application/pdf",
                4000
        );
        assertTrue(res.isSuccess());
        assertEquals(DocumentTextExtractor.FileKind.PDF, res.getFileKind());
        assertTrue(res.getText().contains("Hello World"));
        assertTrue(res.getText().contains("Active Repetition"));
    }

    @Test
    public void rejectEncryptedPdfWithClearError() {
        byte[] encryptedPdf = ("%PDF-1.5\n1 0 obj << /Filter /Standard /Encrypt 2 0 R >> endobj\n"
                + "2 0 obj << /Encrypt /V 4 >> endobj\n%%EOF").getBytes(StandardCharsets.ISO_8859_1);
        DocumentTextExtractor.ExtractionResult res = DocumentTextExtractor.extract(
                new ByteArrayInputStream(encryptedPdf),
                "secret.pdf",
                "application/pdf",
                4000
        );
        assertFalse(res.isSuccess());
        assertEquals(DocumentTextExtractor.ErrorCode.ENCRYPTED_PDF, res.getErrorCode());
    }

    @Test
    public void reportNoExtractableTextOnScannedEmptyPdf() {
        byte[] scannedPdf = ("%PDF-1.4\n1 0 obj << /Type /XObject /Subtype /Image >>\n"
                + "stream\nFAKEIMAGEBYTES\nendstream\nendobj\n%%EOF").getBytes(StandardCharsets.ISO_8859_1);
        DocumentTextExtractor.ExtractionResult res = DocumentTextExtractor.extract(
                new ByteArrayInputStream(scannedPdf),
                "scan.pdf",
                "application/pdf",
                4000
        );
        assertFalse(res.isSuccess());
        assertEquals(DocumentTextExtractor.ErrorCode.NO_EXTRACTABLE_TEXT, res.getErrorCode());
    }

    private static byte[] deflate(byte[] input) throws IOException {
        Deflater deflater = new Deflater();
        deflater.setInput(input);
        deflater.finish();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[512];
        while (!deflater.finished()) {
            int n = deflater.deflate(buf);
            out.write(buf, 0, n);
        }
        deflater.end();
        return out.toByteArray();
    }
}
