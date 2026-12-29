package com.fraudgpt.backend.document;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.openxml4j.exceptions.InvalidFormatException;
import org.apache.poi.openxml4j.opc.OPCPackage;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamReader;

@Component
public class DocumentTextExtractor {

    private static final int MAX_EXTRACTED_CHARS = 200_000;
    private static final int MAX_ZIP_ENTRIES = 50;
    private static final int MAX_ZIP_ENTRY_BYTES = 512 * 1024;
    private static final int MAX_ZIP_TOTAL_BYTES = 5 * 1024 * 1024;

    static final Set<String> TEXT_EXTENSIONS = Set.of(
            ".txt", ".md", ".markdown", ".csv", ".tsv", ".json", ".xml", ".html", ".htm",
            ".log", ".yaml", ".yml", ".ini", ".cfg", ".properties", ".toml",
            ".java", ".js", ".jsx", ".mjs", ".cjs", ".ts", ".tsx", ".py", ".css",
            ".scss", ".sql", ".sh", ".zsh", ".c", ".cpp", ".h", ".go", ".rs", ".kt", ".swift");

    String extract(byte[] bytes, String mediaType, String originalName)
            throws IOException, InvalidFormatException {
        String lower = originalName == null ? "" : originalName.toLowerCase(Locale.ROOT);
        if ("application/zip".equals(mediaType) || lower.endsWith(".zip")) {
            return limit(extractZip(bytes));
        }
        if ("application/pdf".equals(mediaType) || lower.endsWith(".pdf")) {
            try (PDDocument document = Loader.loadPDF(bytes)) {
                return limit(new PDFTextStripper().getText(document));
            }
        }
        if ("application/vnd.openxmlformats-officedocument.wordprocessingml.document".equals(mediaType)
                || lower.endsWith(".docx")) {
            return limit(extractDocx(bytes));
        }
        if ((mediaType != null && (mediaType.startsWith("text/")
                || mediaType.equals("application/json")
                || mediaType.equals("application/xml")))
                || isTextExtension(lower)) {
            return limit(new String(bytes, detectCharset(bytes)).strip());
        }
        throw new IllegalArgumentException("Unsupported document format");
    }

    private String extractDocx(byte[] bytes) throws IOException, InvalidFormatException {
        try {
            return extractDocxWithPoi(bytes);
        } catch (Exception poiFailure) {
            String fallback = extractDocxXmlFallback(bytes);
            if (!fallback.isBlank()) {
                return fallback;
            }
            if (poiFailure instanceof IOException io) throw io;
            if (poiFailure instanceof InvalidFormatException invalid) throw invalid;
            throw new IOException("Could not parse DOCX document", poiFailure);
        }
    }

    private String extractDocxWithPoi(byte[] bytes) throws IOException, InvalidFormatException {
        List<String> sections = new ArrayList<>();
        try (OPCPackage opc = OPCPackage.open(new ByteArrayInputStream(bytes));
             XWPFDocument document = new XWPFDocument(opc)) {
            for (XWPFParagraph paragraph : document.getParagraphs()) {
                if (!paragraph.getText().isBlank()) {
                    sections.add(paragraph.getText());
                }
            }
            for (XWPFTable table : document.getTables()) {
                for (XWPFTableRow row : table.getRows()) {
                    List<String> cells = new ArrayList<>();
                    for (XWPFTableCell cell : row.getTableCells()) {
                        String value = cell.getText();
                        if (!value.isBlank()) cells.add(value);
                    }
                    if (!cells.isEmpty()) sections.add(String.join(" | ", cells));
                }
            }
        }
        return String.join("\n", sections);
    }

    String extractDocxXmlFallback(byte[] bytes) throws IOException {
        XMLInputFactory factory = XMLInputFactory.newInstance();
        factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
        factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);

        StringBuilder result = new StringBuilder();
        int xmlEntriesBudget = 8;
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null && xmlEntriesBudget > 0) {
                String name = entry.getName().replace('\\', '/').toLowerCase(Locale.ROOT);
                // Only inspect document body, headers, footers, footnotes — skip huge word/media/* images.
                boolean isReadablePart = name.equals("word/document.xml")
                        || name.startsWith("word/header") && name.endsWith(".xml")
                        || name.startsWith("word/footer") && name.endsWith(".xml")
                        || name.equals("word/footnotes.xml")
                        || name.equals("word/endnotes.xml");
                if (entry.isDirectory() || !isReadablePart) {
                    zip.closeEntry();
                    continue;
                }
                xmlEntriesBudget--;
                byte[] xmlBytes = readBounded(zip, 8 * 1024 * 1024);
                parseWordXmlText(factory, xmlBytes, result);
                if (result.length() >= MAX_EXTRACTED_CHARS) {
                    break;
                }
                zip.closeEntry();
            }
        }
        return result.toString().strip();
    }

    private void parseWordXmlText(XMLInputFactory factory, byte[] xmlBytes, StringBuilder out) {
        try {
            XMLStreamReader reader = factory.createXMLStreamReader(new ByteArrayInputStream(xmlBytes));
            boolean inText = false;
            while (reader.hasNext() && out.length() < MAX_EXTRACTED_CHARS) {
                int event = reader.next();
                if (event == XMLStreamConstants.START_ELEMENT) {
                    String local = reader.getLocalName();
                    if ("t".equals(local) || "delText".equals(local)) {
                        inText = true;
                    } else if ("tab".equals(local)) {
                        out.append('\t');
                    } else if ("br".equals(local) || "cr".equals(local)) {
                        out.append('\n');
                    }
                } else if (event == XMLStreamConstants.CHARACTERS && inText) {
                    out.append(reader.getText());
                } else if (event == XMLStreamConstants.END_ELEMENT) {
                    String local = reader.getLocalName();
                    if ("t".equals(local) || "delText".equals(local)) {
                        inText = false;
                    } else if ("p".equals(local) || "tr".equals(local)) {
                        if (out.length() > 0 && out.charAt(out.length() - 1) != '\n') {
                            out.append('\n');
                        }
                    } else if ("tc".equals(local)) {
                        out.append(" | ");
                    }
                }
            }
            reader.close();
        } catch (Exception ignored) {
            // Stop gracefully on malformed/truncated XML tail while keeping extracted prefix
        }
    }

    private String extractZip(byte[] bytes) throws IOException {
        StringBuilder output = new StringBuilder();
        List<String> skippedSensitive = new ArrayList<>();
        int entriesSeen = 0;
        int extractedFiles = 0;
        long totalBytesRead = 0;

        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null && entriesSeen < MAX_ZIP_ENTRIES) {
                entriesSeen++;
                if (entry.isDirectory()) {
                    zip.closeEntry();
                    continue;
                }
                String name = entry.getName().replace('\\', '/');
                String lower = name.toLowerCase(Locale.ROOT);
                if (name.contains("..")
                        || name.startsWith("/")
                        || lower.contains("__macosx/")
                        || lower.contains("/.git/")
                        || lower.startsWith(".git/")
                        || lower.contains("/node_modules/")
                        || lower.startsWith("node_modules/")
                        || lower.endsWith(".ds_store")) {
                    zip.closeEntry();
                    continue;
                }
                String fileName = lower.contains("/") ? lower.substring(lower.lastIndexOf('/') + 1) : lower;
                if (isSensitiveEntryName(fileName)) {
                    skippedSensitive.add(name);
                    zip.closeEntry();
                    continue;
                }
                if (!(isTextExtension(lower) || lower.endsWith(".pdf") || lower.endsWith(".docx"))) {
                    zip.closeEntry();
                    continue;
                }
                if (totalBytesRead >= MAX_ZIP_TOTAL_BYTES || output.length() >= MAX_EXTRACTED_CHARS) {
                    output.append("\n[Archive truncated due to size limit]\n");
                    break;
                }

                int remainingBudget = (int) Math.min(MAX_ZIP_ENTRY_BYTES, MAX_ZIP_TOTAL_BYTES - totalBytesRead);
                byte[] entryBytes = readBounded(zip, remainingBudget);
                totalBytesRead += entryBytes.length;

                String text = "";
                try {
                    if (lower.endsWith(".pdf")) {
                        try (PDDocument doc = Loader.loadPDF(entryBytes)) {
                            text = new PDFTextStripper().getText(doc).strip();
                        }
                    } else if (lower.endsWith(".docx")) {
                        text = extractDocx(entryBytes).strip();
                    } else {
                        text = new String(entryBytes, detectCharset(entryBytes)).strip();
                    }
                } catch (Exception ignored) {
                    text = "";
                }

                if (!text.isBlank()) {
                    extractedFiles++;
                    String snippet = text.length() > 16_000 ? text.substring(0, 16_000) + "\n[...truncated]" : text;
                    output.append("\n--- File: ").append(name).append(" ---\n").append(snippet).append("\n");
                }
                zip.closeEntry();
            }
        }

        if (!skippedSensitive.isEmpty()) {
            output.append("\n[Skipped sensitive-looking files for security: ")
                    .append(String.join(", ", skippedSensitive))
                    .append("]\n");
        }
        if (extractedFiles == 0 && output.isEmpty()) {
            return "";
        }
        return "ZIP archive contents (" + extractedFiles + " readable file(s) extracted):\n" + output;
    }

    private byte[] readBounded(ZipInputStream zip, int maxBytes) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] chunk = new byte[8192];
        int total = 0;
        int read;
        while (total < maxBytes && (read = zip.read(chunk, 0, Math.min(chunk.length, maxBytes - total))) != -1) {
            buffer.write(chunk, 0, read);
            total += read;
        }
        return buffer.toByteArray();
    }

    static boolean isTextExtension(String lowerName) {
        for (String ext : TEXT_EXTENSIONS) {
            if (lowerName.endsWith(ext)) return true;
        }
        return false;
    }

    private boolean isSensitiveEntryName(String lowerFileName) {
        return lowerFileName.equals(".env")
                || lowerFileName.startsWith(".env.")
                || lowerFileName.endsWith(".pem")
                || lowerFileName.endsWith(".key")
                || lowerFileName.endsWith(".p12")
                || lowerFileName.endsWith(".jks")
                || lowerFileName.endsWith(".keystore");
    }

    String limit(String text) {
        if (text == null) return "";
        String normalized = text.replace('\u0000', ' ').strip();
        return normalized.length() <= MAX_EXTRACTED_CHARS
                ? normalized
                : normalized.substring(0, MAX_EXTRACTED_CHARS);
    }

    private Charset detectCharset(byte[] bytes) {
        if (bytes.length >= 3
                && (bytes[0] & 0xff) == 0xef
                && (bytes[1] & 0xff) == 0xbb
                && (bytes[2] & 0xff) == 0xbf) {
            return StandardCharsets.UTF_8;
        }
        if (bytes.length >= 2
                && (bytes[0] & 0xff) == 0xff
                && (bytes[1] & 0xff) == 0xfe) {
            return Charset.forName("UTF-16");
        }
        if (bytes.length >= 2
                && (bytes[0] & 0xff) == 0xfe
                && (bytes[1] & 0xff) == 0xff) {
            return Charset.forName("UTF-16");
        }
        return StandardCharsets.UTF_8;
    }
}
