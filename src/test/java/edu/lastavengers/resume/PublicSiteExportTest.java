package edu.lastavengers.resume;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import jakarta.servlet.ServletContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.ui.ExtendedModelMap;
import org.thymeleaf.spring6.view.ThymeleafViewResolver;
import tools.jackson.databind.ObjectMapper;

import static edu.lastavengers.resume.ResumeController.Layout;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class PublicSiteExportTest {
    @Autowired ServletContext servlet;
    @Autowired ThymeleafViewResolver views;
    private final Path output = Path.of("target/public-site");

    // Render only blank fields and fictional samples. No HTTP server, user session or database.
    @Test
    void exportBrowserEdition() throws Exception {
        Files.createDirectories(output);
        var model = new ExtendedModelMap();
        model.addAttribute("layouts", Layout.values());
        model.addAttribute("layout", Layout.CLASSIC);
        model.addAttribute("accountsEnabled", false);
        model.addAttribute("browserEdition", true);
        model.addAttribute("draft", new ResumeDraft("", "", "", "", "", "", "", "", "", "",
                "", "", "", "", "", "", "", "", List.of(), List.of(), List.of(), List.of()));
        render("index", model, "data-layout=\"ENGINEERING\"");
        render("builder", model, "name=\"projects[0].title\"");

        var catalog = new ExtendedModelMap();
        ProgramCatalog.addTo(catalog);
        var layouts = new LinkedHashMap<String, List<String>>();
        for (Layout layout : Layout.values()) layouts.put(layout.name(), layout.getSections());
        catalog.addAttribute("layouts", layouts);
        Files.writeString(output.resolve("catalog.js"), "const {programs, roleTips, layouts} = "
                + new ObjectMapper().writeValueAsString(catalog) + ";\n");
        // The public checker uses the same discipline-specific examples as the Java app.
        var guides = new LinkedHashMap<String, RoleGuide>();
        ProgramCatalog.suggestions().values().stream().flatMap(fields -> fields.values().stream())
                .flatMap(List::stream).distinct().forEach(role ->
                        guides.put(role, RoleGuide.forTitle(ResumeChecklist.words(role))));
        for (String role : List.of("Java Developer", "Java Backend Developer", "Java Backend Engineer",
                "Software Developer", "Data Scientist", "Web Developer", "Front End Developer",
                "Human Resources", "Nursing", "Clinical Research Assistant", "UX Designer", "Product Designer")) {
            guides.putIfAbsent(role, RoleGuide.forTitle(ResumeChecklist.words(role)));
        }
        Files.writeString(output.resolve("guides.js"), "export const guides = "
                + new ObjectMapper().writeValueAsString(guides) + ";\n");
        copy("src/main/resources/static", "style.css", "programs.js", "entries.js", "reader.js", "word-worker.js");
        copy("src/test/resources/pages", "gallery.js", "local.js", "local.css", "checker.css",
                "rubric.js", "drafts.js");
        Files.createDirectories(output.resolve("readers"));
        copy("src/main/resources/static", "readers/pdf.min.js", "readers/pdf.worker.min.js",
                "readers/pdf-LICENSE.txt", "readers/fflate.js", "readers/fflate-LICENSE.txt");
        Files.createDirectories(output.resolve("stage"));
        copy("src/main/resources/static", "stage/show.js", "stage/show.css", "stage/scene.js",
                "stage/energy.js", "stage/gsap.min.js", "stage/ScrollTrigger.min.js",
                "stage/three.module.min.js", "stage/three.core.min.js", "stage/LICENSE");
    }

    private void render(String page, Map<String, Object> model, String expected) throws Exception {
        var response = new MockHttpServletResponse();
        response.setCharacterEncoding(UTF_8.name());
        var view = views.resolveViewName("public-" + page, Locale.ENGLISH);
        assertNotNull(view);
        view.render(model, new MockHttpServletRequest(servlet), response);
        String html = response.getContentAsString();
        assertTrue(html.contains(expected), page);
        for (String forbidden : List.of("_csrf", "/login", "/drafts", "localhost", "action=\"",
                "src=\"/", "href=\"/", "type=\"password\"", "github-connect", "th:")) {
            assertFalse(html.contains(forbidden), page + " contains " + forbidden);
        }
        assertTrue(html.contains("connect-src 'none'"));
        assertTrue(html.contains("form-action 'none'"));
        assertTrue(html.contains("worker-src 'self'"));
        assertTrue(html.contains("id=\"resume-file\""));
        assertTrue(html.contains("id=\"revision\""));
        if (page.equals("builder")) {
            assertTrue(html.contains("id=\"device-library\""));
            assertTrue(html.contains("id=\"draft-files\""));
            assertTrue(html.contains("id=\"save-draft\""));
            assertTrue(html.contains("id=\"open-draft\""));
            assertTrue(html.contains("src=\"drafts.js\""));
        } else {
            assertTrue(html.contains("href=\"builder.html#my-resumes\""));
        }
        Files.writeString(output.resolve(page + ".html"), html);
    }

    private void copy(String directory, String... names) throws Exception {
        for (String name : names) {
            Files.copy(Path.of(directory, name), output.resolve(name), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
