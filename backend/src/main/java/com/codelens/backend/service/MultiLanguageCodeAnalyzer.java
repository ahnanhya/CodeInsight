package com.codelens.backend.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;

import com.codelens.backend.entity.CodeFinding;

/**
 * Dispatches source to the existing Java analyser or lightweight baseline
 * analysers for C, C++ and Python. These baseline checks are heuristic and
 * intentionally do not execute repository code.
 */
@Service
public class MultiLanguageCodeAnalyzer {

    private static final Pattern PYTHON_FUNCTION = Pattern.compile("^\\s*def\\s+([A-Za-z_][A-Za-z0-9_]*)\\s*\\(");

    private final JavaCodeAnalyzer javaCodeAnalyzer;

    public MultiLanguageCodeAnalyzer(JavaCodeAnalyzer javaCodeAnalyzer) {
        this.javaCodeAnalyzer = javaCodeAnalyzer;
    }

    public boolean supports(String path) {
        return languageFor(path) != null;
    }

    public String languageFor(String path) {
        if (path == null) return null;
        String lower = path.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".java")) return "JAVA";
        if (lower.endsWith(".c") || lower.endsWith(".h")) return "C";
        if (lower.endsWith(".cc") || lower.endsWith(".cpp") || lower.endsWith(".cxx")
                || lower.endsWith(".hpp") || lower.endsWith(".hh") || lower.endsWith(".hxx")) return "CPP";
        if (lower.endsWith(".py")) return "PYTHON";
        return null;
    }

    public List<CodeFinding> analyze(String filePath, String source) throws IOException {
        String language = languageFor(filePath);
        if (language == null) return List.of();
        List<CodeFinding> findings;
        if ("JAVA".equals(language)) {
            Path temporary = Files.createTempFile("codeinsight-java-", ".java");
            try {
                Files.writeString(temporary, source);
                findings = javaCodeAnalyzer.analyzeFile(temporary.toFile());
            } catch (RuntimeException parseError) {
                CodeFinding parseFinding = new CodeFinding();
                parseFinding.setIssueType("JAVA_PARSE_ERROR");
                parseFinding.setDescription("Java source could not be parsed; remaining Java checks were skipped for this file.");
                parseFinding.setLineNumber(1);
                parseFinding.setSeverity("MEDIUM");
                parseFinding.setAiRecommendation("Check the syntax near the parser-reported location and rerun the analysis.");
                findings = new ArrayList<>(List.of(parseFinding));
            } finally {
                Files.deleteIfExists(temporary);
            }
        } else {
            findings = analyzeBaseline(language, filePath, source);
        }
        for (CodeFinding finding : findings) {
            finding.setLanguage(language);
            finding.setFileName(filePath);
        }
        return findings;
    }

    private List<CodeFinding> analyzeBaseline(String language, String filePath, String source) {
        List<CodeFinding> findings = new ArrayList<>();
        String[] lines = source.split("\\R", -1);
        int nonBlank = 0;
        for (int index = 0; index < lines.length; index++) {
            String line = lines[index];
            String trimmed = line.trim();
            int lineNumber = index + 1;
            if (!trimmed.isEmpty()) nonBlank++;

            if (line.length() > 120) {
                add(findings, language, filePath, "LONG_LINE", "Line exceeds 120 characters.",
                        lineNumber, "LOW", "Break the statement into readable lines where practical.");
            }

            if ("PYTHON".equals(language)) {
                Matcher function = PYTHON_FUNCTION.matcher(line);
                if (function.find() && function.group(1).length() > 30) {
                    add(findings, language, filePath, "LONG_FUNCTION_NAME",
                            "Python function name is unusually long.", lineNumber, "LOW",
                            "Consider a shorter descriptive snake_case name.");
                }
                if (trimmed.startsWith("except:") || trimmed.startsWith("except Exception:")) {
                    add(findings, language, filePath, "BROAD_EXCEPTION_HANDLER",
                            "A broad exception handler was detected.", lineNumber, "MEDIUM",
                            "Catch the specific exception types that the code can handle.");
                }
                if (trimmed.matches(".*\\b(pass)\\s*(#.*)?$")) {
                    add(findings, language, filePath, "PASS_STATEMENT",
                            "A pass statement leaves this block without an implementation.",
                            lineNumber, "LOW", "Confirm that an intentionally empty block is required.");
                }
                if (trimmed.matches("^\\s*print\\s*\\(.*")) {
                    add(findings, language, filePath, "DIRECT_PRINT",
                            "Direct print output was detected.", lineNumber, "LOW",
                            "Use a logging module for application diagnostics where appropriate.");
                }
            } else {
                if (trimmed.matches(".*\\bgets\\s*\\(.*") || trimmed.matches(".*\\bstrcpy\\s*\\(.*")) {
                    add(findings, language, filePath, "UNSAFE_C_STRING_FUNCTION",
                            "Potentially unsafe C string function detected.", lineNumber, "HIGH",
                            "Use a bounded alternative and validate destination buffer capacity.");
                }
                if (trimmed.matches(".*\\bmalloc\\s*\\(.*") || trimmed.matches(".*\\bcalloc\\s*\\(.*")) {
                    add(findings, language, filePath, "MANUAL_MEMORY_ALLOCATION",
                            "Manual heap allocation detected; verify that all paths release the memory.",
                            lineNumber, "MEDIUM", "Check allocation results and ensure matching free() calls on every path.");
                }
                if (trimmed.matches(".*\\bnew\\s+[A-Za-z_].*")) {
                    add(findings, language, filePath, "RAW_NEW_ALLOCATION",
                            "C++ dynamic allocation detected; verify ownership and lifetime.",
                            lineNumber, "LOW", "Prefer RAII types such as std::vector or smart pointers where suitable.");
                }
                if (trimmed.matches(".*\\bprintf\\s*\\(.*") || trimmed.matches(".*\\bstd::cout\\s*<<.*")) {
                    add(findings, language, filePath, "DIRECT_CONSOLE_OUTPUT",
                            "Direct console output detected.", lineNumber, "LOW",
                            "Consider a project-appropriate logging approach for production diagnostics.");
                }
                if (trimmed.matches(".*\\b(TODO|FIXME)\\b.*")) {
                    add(findings, language, filePath, "TODO_MARKER",
                            "A TODO or FIXME marker remains in the source.", lineNumber, "LOW",
                            "Review the marker and track the remaining work.");
                }
            }
        }

        if (nonBlank > 500) {
            add(findings, language, filePath, "LARGE_SOURCE_FILE",
                    "Source file contains more than 500 non-empty lines.", 1, "LOW",
                    "Consider splitting the file into smaller modules with focused responsibilities.");
        }
        return findings;
    }

    private void add(List<CodeFinding> findings, String language, String filePath,
                     String issueType, String description, int line, String severity,
                     String recommendation) {
        CodeFinding finding = new CodeFinding();
        finding.setLanguage(language);
        finding.setFileName(filePath);
        finding.setIssueType(issueType);
        finding.setDescription(description);
        finding.setLineNumber(line);
        finding.setSeverity(severity);
        finding.setAiRecommendation(recommendation);
        findings.add(finding);
    }
}
