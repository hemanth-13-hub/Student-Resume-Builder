package edu.lastavengers.resume;

import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/** Conservative English suggestions for review. No résumé text is sent to a service. */
final class Proofreader {
    private static final Map<String, String> SPELLING = Map.ofEntries(
        Map.entry("experiance", "experience"), Map.entry("expereince", "experience"),
        Map.entry("experince", "experience"), Map.entry("managment", "management"),
        Map.entry("developement", "development"), Map.entry("devoloped", "developed"),
        Map.entry("developped", "developed"), Map.entry("implemeted", "implemented"),
        Map.entry("succesfully", "successfully"), Map.entry("successfull", "successful"),
        Map.entry("responsibilites", "responsibilities"), Map.entry("responsable", "responsible"),
        Map.entry("acheived", "achieved"), Map.entry("achievments", "achievements"),
        Map.entry("recieved", "received"), Map.entry("recieve", "receive"),
        Map.entry("collabrated", "collaborated"), Map.entry("communciation", "communication"),
        Map.entry("comunication", "communication"), Map.entry("proffesional", "professional"),
        Map.entry("proficent", "proficient"), Map.entry("analysys", "analysis"),
        Map.entry("certfications", "certifications"), Map.entry("intership", "internship"),
        Map.entry("educaton", "education"), Map.entry("univeristy", "university"),
        Map.entry("technolgy", "technology"), Map.entry("techincal", "technical"),
        Map.entry("programing", "programming"), Map.entry("efficency", "efficiency"),
        Map.entry("optmized", "optimized"), Map.entry("increasd", "increased"),
        Map.entry("maintaned", "maintained"), Map.entry("desgined", "designed"),
        Map.entry("improvment", "improvement"), Map.entry("knowlege", "knowledge"),
        Map.entry("teh", "the"), Map.entry("seperate", "separate"));

    // Protect whole addresses and paths before examining individual words.
    private static final Pattern TOKEN = Pattern.compile("\\S+");
    private static final Pattern PROTECTED = Pattern.compile("[@/\\\\_]|\\.[a-zA-Z]{2,}");
    private static final Pattern WORD = Pattern.compile("(?<![\\p{L}\\p{N}])[A-Za-z]+(?![\\p{L}\\p{N}])");
    private static final Pattern DOUBLE = Pattern.compile("(?i)\\b(the|a|an|to|with|for|and|in|of|on|by|from|using|as)(?:[ \\t]+\\1\\b)++");
    private static final Pattern PHRASE = Pattern.compile(
        "(?i)\\b(a|an|proficient|projects|results|skills|tools|i|we) "
        + "(engineer|intern|application|automated|api|analyst|university|user|team|on|was|is|has)\\b");

    static String suggest(String line) {
        var protectedText = TOKEN.matcher(line);
        var result = new StringBuilder();
        int start = 0;
        while (protectedText.find()) {
            if (!PROTECTED.matcher(protectedText.group()).find()) continue;
            result.append(prose(line.substring(start, protectedText.start()))).append(protectedText.group());
            start = protectedText.end();
        }
        return result.append(prose(line.substring(start))).toString();
    }

    private static String prose(String text) {
        String spelling = WORD.matcher(text).replaceAll(match -> {
            String word = match.group();
            String correction = SPELLING.get(word.toLowerCase(Locale.ROOT));
            return correction == null ? word : preserveCase(word, correction);
        });
        String single = DOUBLE.matcher(spelling).replaceAll("$1");
        return PHRASE.matcher(single).replaceAll(match -> {
            String left = match.group(1), right = match.group(2);
            return switch (match.group().toLowerCase(Locale.ROOT)) {
                case "a engineer", "a intern", "a application", "a automated", "a api", "a analyst" ->
                    preserveCase(left, "an") + " " + right;
                case "an university", "an user", "an team" -> preserveCase(left, "a") + " " + right;
                case "proficient on" -> left + " " + preserveCase(right, "in");
                case "projects was", "results was", "skills was", "tools was", "we was" ->
                    left + " " + preserveCase(right, "were");
                case "projects is", "results is", "skills is", "tools is", "we is" ->
                    left + " " + preserveCase(right, "are");
                case "i has", "we has" -> left + " " + preserveCase(right, "have");
                default -> match.group();
            };
        });
    }

    private static String preserveCase(String original, String replacement) {
        if (original.length() > 1 && original.equals(original.toUpperCase(Locale.ROOT))) {
            return replacement.toUpperCase(Locale.ROOT);
        }
        return Character.isUpperCase(original.charAt(0))
            ? Character.toUpperCase(replacement.charAt(0)) + replacement.substring(1) : replacement;
    }
}
