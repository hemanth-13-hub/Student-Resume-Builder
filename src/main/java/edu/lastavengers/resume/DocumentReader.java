package edu.lastavengers.resume;

import java.io.*;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.Pattern;

import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.openpdf.text.pdf.PdfName;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;
import org.springframework.web.multipart.MultipartFile;

/** Parse student files in a short-lived JVM with a bounded heap, using pipes instead of saved files. */
final class DocumentReader {
    record Result(String text, int pages, List<ResumeChecklist.Check> checks) {}
    static final int LIMIT = 2_000_000;
    private static final Semaphore SLOTS = new Semaphore(2);
    static final String BAD_FILE = "Choose a readable, unencrypted PDF or DOCX with selectable text on each page.";

    static Result read(MultipartFile file) {
        return read(file, System.getenv("RESUME_READER_SOCKET"));
    }

    static Result read(MultipartFile file, String socket) {
        String name = file.getOriginalFilename();
        if (name == null || !name.matches("(?i)[a-z0-9][a-z0-9_]*\\.(pdf|docx)")) {
            throw new IllegalArgumentException("Use a PDF or DOCX with letters, numbers and underscores, such as FirstName_LastName_Resume.pdf.");
        }
        if (file.isEmpty() || file.getSize() >= LIMIT) {
            throw new IllegalArgumentException("Choose a nonempty file under 2 MB.");
        }
        if (!SLOTS.tryAcquire()) throw new IllegalArgumentException("The document reader is busy. Try again shortly.");
        try {
            boolean pdf = name.toLowerCase(Locale.ROOT).endsWith(".pdf");
            byte[] bytes = file.getBytes();
            if (socket != null) return ReaderSocket.request(socket, bytes, pdf);
            return parse(bytes, pdf);
        } catch (IOException ex) {
            throw new IllegalArgumentException(BAD_FILE);
        } finally {
            SLOTS.release();
        }
    }

    static Result parse(byte[] bytes, boolean pdf) throws IOException {
        String cp = System.getProperty("surefire.test.class.path", System.getProperty("java.class.path"));
        var args = new ArrayList<>(List.of(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
            "-Xmx128m", "-Djava.awt.headless=true", "-XX:+ExitOnOutOfMemoryError"));
        if (cp.endsWith(".jar") && !cp.contains(File.pathSeparator)) {
            args.addAll(List.of("-jar", cp));
        } else {
            args.addAll(List.of("-cp", cp, ResumeApplication.class.getName()));
        }
        args.add("--read-resume");
        var builder = new ProcessBuilder(args).redirectError(ProcessBuilder.Redirect.DISCARD);
        builder.environment().keySet().removeIf(key -> !key.equalsIgnoreCase("SystemRoot"));
        var worker = builder.start();
        CompletableFuture.delayedExecutor(12, TimeUnit.SECONDS).execute(() -> {
            if (worker.isAlive()) worker.destroyForcibly();
        });
        try (var input = new DataInputStream(worker.getInputStream())) {
            try (var output = new DataOutputStream(worker.getOutputStream())) {
                output.writeBoolean(pdf);
                output.write(bytes);
            }
            return readResult(input);
        } finally {
            worker.destroyForcibly();
        }
    }

    static Result readResult(DataInputStream input) throws IOException {
        int pages = input.readInt();
        if (pages == -1) throw new IllegalArgumentException("Use a résumé of at most two pages.");
        if (pages < 0 || pages > 2) throw new IOException();
        String text = input.readUTF();
        if (text.length() > 20000 || text.isBlank()) throw new IOException();
        int count = input.readUnsignedByte();
        if (count > 16) throw new IOException();
        List<ResumeChecklist.Check> checks = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            var check = new ResumeChecklist.Check(input.readUTF(), input.readBoolean(), input.readUTF());
            if (check.label().length() > 100 || check.suggestion().length() > 500) throw new IOException();
            checks.add(check);
        }
        return new Result(text, pages, checks);
    }

    static void writeResult(DataOutputStream output, Result result) throws IOException {
        output.writeInt(result.pages());
        if (result.pages() == -1) return;
        output.writeUTF(result.text());
        output.writeByte(result.checks().size());
        for (var check : result.checks()) {
            output.writeUTF(check.label());
            output.writeBoolean(check.passed());
            output.writeUTF(check.suggestion());
        }
    }

    // Worker entry point. No Spring context, persistence or account credentials.
    static void run() {
        try (var input = new DataInputStream(System.in); var output = new DataOutputStream(System.out)) {
            boolean pdf = input.readBoolean();
            byte[] bytes = input.readNBytes(LIMIT);
            if (bytes.length >= LIMIT) return;
            Result result = pdf ? pdf(bytes) : word(bytes);
            if (result.pages() != -1 && (result.text().length() > 20000
                    || result.text().codePoints().noneMatch(Character::isLetter))) return;
            writeResult(output, result);
        } catch (Exception | StackOverflowError invalid) {
            // EOF tells the caller to show a generic message without leaking parser details.
        }
    }

    private static Result pdf(byte[] bytes) throws IOException {
        if (bytes.length < 5 || bytes[0] != '%' || bytes[1] != 'P' || bytes[2] != 'D'
                || bytes[3] != 'F' || bytes[4] != '-') throw new IOException();
        try (var reader = new PdfReader(bytes)) {
            if (reader.isEncrypted()) throw new IOException();
            int pages = reader.getNumberOfPages();
            if (pages > 2) return new Result("", -1, List.of());
            var parser = new PdfTextExtractor(reader);
            StringBuilder text = new StringBuilder();
            boolean images = false;
            for (int page = 1; page <= pages; page++) {
                String part = parser.getTextFromPage(page);
                if (part.codePoints().noneMatch(Character::isLetter)) throw new IOException();
                text.append(part).append('\n');
                var resources = reader.getPageN(page).getAsDict(PdfName.RESOURCES);
                var objects = resources == null ? null : resources.getAsDict(PdfName.XOBJECT);
                if (objects != null) for (var key : objects.getKeys()) {
                    var object = objects.getAsDict(key);
                    if (object != null && PdfName.IMAGE.equals(object.get(PdfName.SUBTYPE))) images = true;
                }
            }
            return new Result(text.toString(), pages, List.of(
                new ResumeChecklist.Check("PDF image resources", !images, "Remove images and keep the document text-based.")));
        }
    }

    private static Result word(byte[] bytes) throws IOException {
        try (var doc = new XWPFDocument(new ByteArrayInputStream(bytes))) {
            if (!doc.getPackagePart().getContentType().equals(
                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml")) throw new IOException();
            StringJoiner text = new StringJoiner("\n");
            for (var p : doc.getParagraphs()) {
                String prefix = "bullet".equals(p.getNumFmt()) ? "• " : "";
                text.add(prefix + p.getText());
            }
            String xml = doc.getDocument().xmlText();
            List<ResumeChecklist.Check> checks = new ArrayList<>();
            var section = doc.getDocument().getBody().getSectPr();
            if (section != null && section.isSetPgMar()) {
                var margins = section.getPgMar();
                var sides = Arrays.asList(margins.getLeft(), margins.getRight(), margins.getTop(), margins.getBottom());
                if (sides.stream().allMatch(java.math.BigInteger.class::isInstance)) {
                    boolean valid = sides.stream().mapToLong(s -> ((java.math.BigInteger)s).longValue())
                        .allMatch(n -> n >= 720 && n <= 1440);
                    checks.add(new ResumeChecklist.Check("Final section margins", valid, "Set each margin to 0.5–1 inch."));
                }
            }
            checks.add(new ResumeChecklist.Check("Table-free layout", doc.getTables().isEmpty(), "Move table content into regular paragraphs."));
            checks.add(new ResumeChecklist.Check("Header and footer parts", doc.getHeaderList().isEmpty() && doc.getFooterList().isEmpty(),
                "Keep contact details in the document body and remove headers and footers."));
            checks.add(new ResumeChecklist.Check("Graphics and floating content", doc.getAllPictures().isEmpty()
                && !Pattern.compile(":(drawing|pict|txbxContent|object)\\b").matcher(xml).find(), "Remove drawings, text boxes and images."));
            checks.add(new ResumeChecklist.Check("Column settings", !Pattern.compile(":cols\\b[^>]*:num=\"(?!1\")[0-9]+\"").matcher(xml).find(),
                "Use one column throughout."));
            checks.add(new ResumeChecklist.Check("Borders and shading", !Pattern.compile(":(pBdr|pgBorders|shd)\\b").matcher(xml).find(),
                "Remove borders and shading."));
            // A Word document reflows with the installed fonts and printer. Do not trust cached page counts.
            return new Result(text.toString(), 0, checks);
        }
    }
}
