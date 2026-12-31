package edu.lastavengers.resume;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

// A suggestion and alternative terms for one check. Extra matches never earn extra points.
record RoleGuide(String suggestion, List<String> terms) {
    private RoleGuide(String suggestion, String... terms) {
        this(suggestion, List.of(terms));
    }

    // The checklist has already converted the title to lowercase words.
    static RoleGuide forTitle(String title) {
        String role = title
            .replaceFirst("^(junior|senior) ", "")
            .replaceFirst(" (intern|internship)$", "");
        return switch (role) {
            // Computing and data
            case "java backend", "java backend developer", "java developer", "java backend engineer" ->
                new RoleGuide("Describe a Java feature you built, such as a Spring Boot API, and how you tested it.",
                    "java", "spring boot", "spring mvc", "jpa", "hibernate", "junit", "jdbc");
            case "software engineer", "software engineering", "software developer" ->
                new RoleGuide("Name the language you used and explain a feature you built or a bug you fixed.",
                    "java", "python", "javascript", "typescript", "c++", "c#", "git", "unit tests", "api", "debugging");
            case "data analyst", "reporting analyst" ->
                new RoleGuide("Describe a question you answered with SQL, a spreadsheet or a dashboard and what you found.",
                    "sql", "excel", "spreadsheet", "tableau", "power bi", "dashboard", "dashboards", "pandas", "data analysis");
            case "machine learning", "machine learning engineer", "data science", "data scientist" ->
                new RoleGuide("Explain what your model predicted and how you evaluated it on held-out data.",
                    "regression", "classification", "clustering", "scikit learn", "pytorch", "tensorflow", "cross validation", "model", "models");
            case "web development", "web developer", "frontend developer", "front end developer" ->
                new RoleGuide("Describe a page you built with HTML, CSS or JavaScript and how you checked it on different screens.",
                    "html", "css", "javascript", "typescript", "react", "vue", "angular", "accessibility", "responsive design");
            case "full stack developer", "fullstack developer" ->
                new RoleGuide("Describe a screen you connected to an API and explain how you stored the data.",
                    "api", "apis", "rest", "graphql", "database", "postgresql", "mysql", "mongodb", "spring boot", "node js");
            case "it support" ->
                new RoleGuide("Describe a support request you handled and how you confirmed that the issue was resolved.",
                    "tickets", "help desk", "troubleshooting", "network", "linux", "windows", "hardware");

            // Engineering
            case "embedded systems", "electronics design" ->
                new RoleGuide("Name a circuit or microcontroller you worked with and what you measured during testing.",
                    "circuit", "circuits", "microcontroller", "arduino", "firmware", "pcb", "oscilloscope", "sensor", "sensors");
            case "electrical design", "power systems" ->
                new RoleGuide("Describe an electrical drawing or power system study you completed and what you checked.",
                    "wiring", "transformer", "substation", "load flow", "power factor", "electrical drawing", "etap", "circuit");
            case "mechanical design" ->
                new RoleGuide("Name a part you designed and the dimensions or tolerances you checked in your CAD model.",
                    "cad", "solidworks", "autocad", "catia", "creo", "tolerances", "assembly", "fea");
            case "manufacturing" ->
                new RoleGuide("Identify a production step you observed or improved and how you assessed quality or cycle time.",
                    "production", "machining", "cnc", "assembly", "cycle time", "quality control", "lean");
            case "site engineering", "civil design" ->
                new RoleGuide("Describe a survey, site inspection or drawing you completed and what it helped the team decide.",
                    "surveying", "survey", "site inspection", "autocad", "revit", "quantity estimation", "concrete", "construction");
            case "vlsi design", "verification engineer" ->
                new RoleGuide("Identify a hardware module you designed or verified and what your simulation checked.",
                    "verilog", "systemverilog", "vhdl", "rtl", "testbench", "fpga", "uvm", "simulation");
            case "structural design", "structural engineer" ->
                new RoleGuide("Describe a structure you modelled and the loads or deflections you studied.",
                    "loads", "beams", "deflection", "reinforcement", "staad", "etabs", "structural analysis");
            case "thermal design engineer" ->
                new RoleGuide("Describe a heat transfer problem and the measurements or simulation results you compared.",
                    "heat transfer", "heat exchanger", "cooling", "cfd", "thermodynamics", "ansys");

            // Business and commerce
            case "financial analyst", "finance" ->
                new RoleGuide("Describe a budget or financial statement you analysed and the decision it informed.",
                    "finance", "financial statements", "budget", "budgeting", "forecast", "forecasting", "valuation", "cash flow");
            case "market research" ->
                new RoleGuide("Describe a customer survey or interviews you conducted and the finding you presented.",
                    "survey", "surveys", "surveyed", "interviews", "interviewed", "focus group", "consumer behaviour", "customer insights", "segmentation");
            case "digital marketing" ->
                new RoleGuide("Name a campaign you worked on and explain which engagement or conversion measure you tracked.",
                    "campaign", "campaigns", "seo", "social media", "conversions", "engagement", "google analytics");
            case "hr", "human resources", "recruitment" ->
                new RoleGuide("Describe a recruitment or onboarding task you handled without naming candidates.",
                    "recruitment", "hiring", "screening", "onboarding", "interviews", "applicants", "candidates");
            case "operations", "supply chain analyst" ->
                new RoleGuide("Show how you tracked orders, stock or delivery times and which delay you identified.",
                    "inventory", "logistics", "procurement", "stock", "orders", "delivery", "lead time", "process mapping");
            case "business analyst" ->
                new RoleGuide("Describe a business requirement you clarified and how your analysis informed a decision.",
                    "requirements", "stakeholders", "process mapping", "user stories", "business case", "dashboard", "sql");
            case "accounts", "audit" ->
                new RoleGuide("Explain which records you compared during a reconciliation or audit and how you reported differences.",
                    "reconciliation", "reconciled", "ledger", "accounting", "invoices", "audit", "tally", "bookkeeping");
            case "tax", "tax assistant" ->
                new RoleGuide("Name a tax worksheet or return you helped prepare and what you checked for accuracy.",
                    "tax", "taxation", "gst", "tds", "returns", "filing");
            case "banking", "credit analyst" ->
                new RoleGuide("Describe a banking case study or credit assessment and the indicators you compared.",
                    "loans", "loan", "credit risk", "cash flow", "repayment", "banking", "financial ratios");

            // Healthcare and science
            case "clinical research", "clinical research assistant" ->
                new RoleGuide("Describe your supervised role in study documentation or data collection. Leave out participant details.",
                    "study protocol", "data collection", "consent", "clinical trial", "case report", "literature review", "study records");
            case "public health", "community health" ->
                new RoleGuide("Describe an outreach activity or community survey and what the team learned. Omit identifying details.",
                    "outreach", "community survey", "health education", "epidemiology", "awareness", "fieldwork", "screening");
            case "nursing" ->
                new RoleGuide("Describe a supervised clinical rotation and your contribution to patient care. Omit patient details.",
                    "patient care", "clinical rotation", "clinical rotations", "ward", "clinical placement", "handover", "care plan");
            case "formulation", "quality assurance", "quality control" ->
                new RoleGuide("Name a quality check or lab report you completed and what you documented.",
                    "quality check", "quality checks", "inspection", "documentation", "validation", "quality testing", "lab report", "audit", "sop");
            case "pharmacovigilance" ->
                new RoleGuide("Describe a supervised safety reporting or literature review task without personal details.",
                    "safety reporting", "adverse event", "adverse events", "case reports", "drug safety", "literature review");
            case "lab research", "lab assistant" ->
                new RoleGuide("Describe how you recorded observations and presented the results of a laboratory assignment.",
                    "lab report", "observations", "laboratory", "measurements", "lab records", "data analysis");
            case "statistical research assistant", "economic research", "policy research" ->
                new RoleGuide("Name a dataset or policy question and explain the method you used to compare findings.",
                    "dataset", "datasets", "regression", "statistical analysis", "survey", "policy brief", "econometrics", "literature review");
            case "research", "research assistant", "psychology research assistant" ->
                new RoleGuide("State your research question, the method you used and one finding you reported.",
                    "literature review", "survey", "interviews", "data collection", "data analysis", "study", "findings");

            // Writing, design and architecture
            case "editorial", "content writing", "reporting" ->
                new RoleGuide("Name a story or article you wrote or edited and explain how you checked your sources.",
                    "article", "articles", "editing", "edited", "proofreading", "published", "interviewed", "fact checking", "copywriting");
            case "ux design", "product design", "ux designer", "product designer" ->
                new RoleGuide("Describe a prototype you tested and how user feedback changed the design.",
                    "prototype", "prototypes", "wireframes", "figma", "usability", "user research", "user testing");
            case "graphic design", "illustration" ->
                new RoleGuide("Describe the audience for a visual project and name the tools or techniques you used.",
                    "typography", "branding", "illustrator", "photoshop", "poster", "illustrations", "sketches", "visual identity");
            case "architectural", "architectural design assistant" ->
                new RoleGuide("Describe a building proposal and what your drawings or model show about the site.",
                    "floor plan", "drawings", "revit", "autocad", "sketchup", "site analysis", "building model");
            case "urban planning", "urban design" ->
                new RoleGuide("Identify a neighbourhood you studied and what your maps or site observations revealed.",
                    "gis", "land use", "mapping", "transport", "zoning", "public space", "site analysis");

            // Law, education and social work
            case "legal", "litigation", "legal research assistant" ->
                new RoleGuide("Describe a case brief or research memo you prepared without identifying clients.",
                    "case law", "case brief", "drafting", "legal research", "research memo", "statutes", "court", "contracts");
            case "compliance" ->
                new RoleGuide("Name a policy or requirement you reviewed and how you documented the review.",
                    "policy", "policies", "regulations", "audit", "controls", "risk assessment", "documentation");
            case "teaching", "teaching assistant", "early years educator", "curriculum assistant" ->
                new RoleGuide("Describe a lesson or learning activity you prepared and how you checked understanding.",
                    "lesson", "lessons", "lesson plan", "classroom", "curriculum", "assessment", "learning activities", "tutoring");
            case "community programs", "field coordinator", "hospital social work", "patient support" ->
                new RoleGuide("Describe an outreach or support activity you coordinated. Leave out personal details.",
                    "outreach", "referrals", "fieldwork", "community service", "volunteers", "casework", "counselling", "counseling", "support services");
            default -> fromTitle(title);
        };
    }

    // Keep custom roles usable even when the catalogue has no relevant guide.
    private static RoleGuide fromTitle(String title) {
        var ignored = Set.of("intern", "internship", "junior", "senior", "trainee", "and", "the", "for");
        var words = Arrays.stream(title.split(" "))
            .filter(word -> !word.isEmpty() && !ignored.contains(word)).distinct().toList();
        return new RoleGuide("Where accurate, describe your work using terms such as "
            + String.join(", ", words) + ".", words);
    }
}
