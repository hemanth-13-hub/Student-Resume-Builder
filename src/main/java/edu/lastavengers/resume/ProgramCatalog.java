package edu.lastavengers.resume;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Each program maps specializations to examples of roles a student can apply for.
final class ProgramCatalog {
    static void addTo(org.springframework.ui.Model model) {
        var programs = suggestions();
        Map<String, String> tips = new LinkedHashMap<>();
        programs.values().stream().flatMap(subjects -> subjects.values().stream())
            .flatMap(List::stream).distinct()
            .forEach(role -> tips.put(role, RoleGuide.forTitle(ResumeChecklist.words(role)).suggestion()));
        model.addAttribute("programs", programs);
        model.addAttribute("roleTips", tips);
    }

    static Map<String, Map<String, List<String>>> suggestions() {
        Map<String, Map<String, List<String>>> programs = new LinkedHashMap<>();

        var engineering = Map.of(
            "Computer Science and Engineering (CSE)", List.of("Java Backend Intern", "Software Engineering Intern", "Data Analyst Intern"),
            "Electronics and Communication Engineering (ECE)", List.of("Embedded Systems Intern", "Electronics Design Intern"),
            "Electrical and Electronics Engineering (EEE)", List.of("Electrical Design Intern", "Power Systems Intern"),
            "Mechanical Engineering", List.of("Mechanical Design Intern", "Manufacturing Intern"),
            "Civil Engineering", List.of("Site Engineering Intern", "Civil Design Intern"),
            "Information Technology", List.of("Web Development Intern", "IT Support Intern"),
            "Artificial Intelligence and Machine Learning", List.of("Machine Learning Intern", "Data Science Intern")
        );
        programs.put("B.Tech", engineering);
        programs.put("B.E.", engineering);

        var postgraduateEngineering = Map.of(
            "Computer Science", List.of("Software Engineer", "Research Assistant"),
            "Data Science", List.of("Data Science Intern", "Machine Learning Engineer"),
            "VLSI Design", List.of("VLSI Design Intern", "Verification Engineer"),
            "Structural Engineering", List.of("Structural Design Intern", "Structural Engineer"),
            "Thermal Engineering", List.of("Thermal Design Engineer", "Research Assistant")
        );
        programs.put("M.Tech", postgraduateEngineering);
        programs.put("M.E.", postgraduateEngineering);

        var computing = Map.of(
            "Software Development", List.of("Software Engineering Intern", "Java Backend Intern"),
            "Web Development", List.of("Frontend Developer Intern", "Full Stack Developer Intern"),
            "Data Analytics", List.of("Data Analyst Intern", "Reporting Analyst")
        );
        programs.put("BCA", computing);
        programs.put("MCA", computing);

        var business = Map.of(
            "Finance", List.of("Financial Analyst Intern", "Finance Intern"),
            "Marketing", List.of("Market Research Intern", "Digital Marketing Intern"),
            "Human Resources", List.of("HR Intern", "Recruitment Intern"),
            "Operations", List.of("Operations Intern", "Supply Chain Analyst"),
            "Business Analytics", List.of("Business Analyst Intern", "Data Analyst Intern")
        );
        programs.put("BBA", business);
        programs.put("MBA", business);
        var commerce = Map.of(
            "Accounting", List.of("Accounts Intern", "Audit Intern"),
            "Taxation", List.of("Tax Intern", "Tax Assistant"),
            "Banking and Finance", List.of("Banking Intern", "Credit Analyst Intern")
        );
        programs.put("B.Com", commerce);
        programs.put("M.Com", commerce);

        programs.put("MBBS", Map.of(
            "Clinical Research", List.of("Clinical Research Assistant", "Research Intern"),
            "Community Medicine", List.of("Public Health Intern", "Community Health Intern")
        ));
        programs.put("B.Sc. Nursing", Map.of(
            "Community Health Nursing", List.of("Community Health Intern", "Public Health Intern"),
            "Medical-Surgical Nursing", List.of("Nursing Intern", "Clinical Research Assistant")
        ));
        programs.put("B.Pharm", Map.of(
            "Pharmaceutics", List.of("Formulation Intern", "Quality Assurance Intern"),
            "Pharmacology", List.of("Pharmacovigilance Intern", "Clinical Research Intern")
        ));

        var science = Map.of(
            "Biotechnology", List.of("Lab Research Intern", "Research Assistant"),
            "Chemistry", List.of("Quality Control Intern", "Lab Assistant"),
            "Statistics", List.of("Data Analyst Intern", "Statistical Research Assistant"),
            "Physics", List.of("Research Assistant", "Lab Assistant"),
            "Computer Science", List.of("Software Engineering Intern", "Data Analyst Intern")
        );
        programs.put("B.Sc.", science);
        programs.put("M.Sc.", science);
        var arts = Map.of(
            "Economics", List.of("Economic Research Intern", "Policy Research Intern"),
            "English", List.of("Editorial Intern", "Content Writing Intern"),
            "Psychology", List.of("Psychology Research Assistant", "Research Intern"),
            "Journalism", List.of("Reporting Intern", "Editorial Intern")
        );
        programs.put("B.A.", arts);
        programs.put("M.A.", arts);
        programs.put("B.Des", Map.of(
            "Interaction Design", List.of("UX Design Intern", "Product Design Intern"),
            "Visual Communication", List.of("Graphic Design Intern", "Illustration Intern")
        ));
        programs.put("B.Arch", Map.of(
            "Architecture", List.of("Architectural Intern", "Architectural Design Assistant"),
            "Urban Design", List.of("Urban Planning Intern", "Urban Design Intern")
        ));
        programs.put("LL.B.", Map.of(
            "Corporate Law", List.of("Legal Intern", "Compliance Intern"),
            "Criminal Law", List.of("Litigation Intern", "Legal Research Assistant")
        ));
        programs.put("B.Ed.", Map.of(
            "Early Childhood Education", List.of("Teaching Assistant", "Early Years Educator"),
            "Secondary Education", List.of("Teaching Intern", "Curriculum Assistant")
        ));
        programs.put("MSW", Map.of(
            "Community Development", List.of("Community Programs Intern", "Field Coordinator"),
            "Medical Social Work", List.of("Hospital Social Work Intern", "Patient Support Intern")
        ));
        return programs;
    }
}
