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
 * Dispatches Java to its parser-based analyser and applies deterministic,
 * source-only security and maintainability checks to C, C++, and Python.
 * These checks do not execute repository code.
 */
@Service
public class MultiLanguageCodeAnalyzer {

    private static final Pattern PYTHON_FUNCTION =
            Pattern.compile("^\\s*def\\s+([A-Za-z_][A-Za-z0-9_]*)\\s*\\(");
    private static final Pattern PYTHON_LONG_FUNCTION_DEFAULT =
            Pattern.compile("\\bdef\\s+\\w+\\s*\\([^\\n)]*=\\s*(?:\\[\\s*\\]|\\{\\s*\\}|set\\s*\\(\\s*\\))");
    private static final Pattern PYTHON_EXCEPTION =
            Pattern.compile("^\\s*except(?:\\s+(?:Exception|BaseException)\\b[^:]*)?\\s*:");
    private static final Pattern PLACEHOLDER_SECRET = Pattern.compile(
            "(?i)^(?:change[_ -]?me|example|placeholder|your[_ -]?.*|dummy|test|xxxx+|\\*+)$");
    private static final Pattern SQL_OPERATION =
            Pattern.compile("(?i)\\b(?:select|insert|update|delete|replace|drop|alter)\\b");
    private static final Pattern SQL_INTERPOLATION = Pattern.compile(
            "(?is)\\bf[\"'].*\\{\\s*[A-Za-z_]"
                    + "|[\"'][^\"']*\\b(?:select|insert|update|delete)\\b[^\"']*[\"']\\s*\\+"
                    + "|\\.format\\s*\\("
                    + "|[\"'][^\"']*%[sdif][^\"']*[\"']\\s*%");

    private static final Pattern PYTHON_EXECUTION_CALL =
            Pattern.compile("\\b(?:eval|exec)\\s*\\(");
    private static final Pattern PYTHON_PICKLE_CALL =
            Pattern.compile("\\b(?:pickle|_pickle)\\s*\\.\\s*(?:load|loads)\\s*\\(");
    private static final Pattern PYTHON_YAML_CALL =
            Pattern.compile("\\byaml\\s*\\.\\s*load\\s*\\(");
    private static final Pattern PYTHON_SUBPROCESS_CALL = Pattern.compile(
            "\\bsubprocess\\s*\\.\\s*(?:run|Popen|call|check_call|check_output)\\s*\\(");
    private static final Pattern PYTHON_EXECUTE_CALL =
            Pattern.compile("\\.\\s*execute\\s*\\(");
    private static final Pattern PYTHON_SHELL_CALL =
            Pattern.compile("\\b(?:os\\s*\\.\\s*system|os\\s*\\.\\s*popen)\\s*\\(");
    private static final Pattern PYTHON_TLS_DISABLED =
            Pattern.compile("\\bverify\\s*=\\s*False\\b");
    private static final Pattern PYTHON_WEAK_HASH =
            Pattern.compile("\\b(?:hashlib\\s*\\.\\s*(?:md5|sha1)|MD5\\s*\\.\\s*new|SHA1\\s*\\.\\s*new)\\s*\\(");
    private static final Pattern PYTHON_INSECURE_TEMP =
            Pattern.compile("\\btempfile\\s*\\.\\s*mktemp\\s*\\(");

    private static final Pattern C_UNSAFE_STRING_CALL = Pattern.compile(
            "\\b(?:gets|strcpy|strcat|sprintf)\\s*\\(");
    private static final Pattern C_FORMAT_CALL = Pattern.compile(
            "\\bprintf\\s*\\(\\s*[A-Za-z_]\\w*"
                    + "|\\bfprintf\\s*\\([^,()]+,\\s*[A-Za-z_]\\w*"
                    + "|\\bsprintf\\s*\\([^,()]+,\\s*[A-Za-z_]\\w*"
                    + "|\\bsnprintf\\s*\\([^,()]+,\\s*[^,()]+,\\s*[A-Za-z_]\\w*");
    private static final Pattern C_UNBOUNDED_SCAN = Pattern.compile(
            "\\b(?:scanf|fscanf|sscanf)\\s*\\([^;\\n]*%s");
    private static final Pattern C_SHELL_CALL =
            Pattern.compile("\\b(?:system|popen)\\s*\\(");
    private static final Pattern C_ALLOCATION_OVERFLOW =
            Pattern.compile("\\b(?:malloc|calloc|realloc)\\s*\\([^;\\n]*(?:\\*|<<)[^;\\n]*\\)");
    private static final Pattern CPP_RAW_OWNERSHIP =
            Pattern.compile("\\bnew\\s+(?:[A-Za-z_:][A-Za-z0-9_:<>]*\\s*(?:\\[[^\\]]*\\])?)");
    private static final Pattern CPP_AUTO_PTR = Pattern.compile("\\b(?:std\\s*::\\s*)?auto_ptr\\s*<");
    private static final Pattern TODO_MARKER = Pattern.compile("\\b(?:TODO|FIXME)\\b");
    private static final Pattern HARDCODED_SECRET_CODE = Pattern.compile(
            "(?i)\\b(?:password|passwd|secret|api[_-]?key|access[_-]?token|auth[_-]?token)\\b"
                    + "\\s*[:=]\\s*[\"']([^\"']{4,})[\"']");
    private static final Pattern JAVA_RUNTIME_EXEC = Pattern.compile("\\bRuntime\\s*\\.\\s*getRuntime\\s*\\(\\s*\\)\\s*\\.\\s*exec\\s*\\(");
    private static final Pattern JAVA_UNSAFE_DESERIALIZATION = Pattern.compile("\\bObjectInputStream\\b|\\.\\s*readObject\\s*\\(");
    private static final Pattern JAVA_WEAK_CRYPTO = Pattern.compile("(?i)\\b(?:MD5|SHA-?1)\\b");
    private static final Pattern JAVA_TLS_TRUST_ALL = Pattern.compile("(?i)\\b(?:trustAllCerts|ALLOW_ALL_HOSTNAME_VERIFIER|NoopHostnameVerifier)\\b");
    private static final Pattern JAVA_SQL_CONCAT = Pattern.compile("(?is)\\b(?:createStatement|prepareStatement|createQuery|nativeQuery)\\s*\\([^;]{0,300}(?:\\+\\s*[A-Za-z_$]|String\\.format\\s*\\()");

    private final JavaCodeAnalyzer javaCodeAnalyzer;

    public MultiLanguageCodeAnalyzer(JavaCodeAnalyzer javaCodeAnalyzer) {
        this.javaCodeAnalyzer = javaCodeAnalyzer;
    }

    public boolean supports(String path) {
        return languageFor(path) != null;
    }

    public String languageFor(String path) {
        if (path == null) {
            return null;
        }
        String extension = path.substring(path.lastIndexOf('.') + 1);
        if ("C".equals(extension) || "H".equals(extension)) {
            return "CPP";
        }
        String lower = path.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".java")) {
            return "JAVA";
        }
        if (lower.endsWith(".c") || lower.endsWith(".h") || lower.endsWith(".inc")) {
            return "C";
        }
        if (lower.endsWith(".cc") || lower.endsWith(".cpp")
                || lower.endsWith(".cxx") || lower.endsWith(".c++")
                || lower.endsWith(".hpp") || lower.endsWith(".h++")
                || lower.endsWith(".hh") || lower.endsWith(".hxx")
                || lower.endsWith(".ipp") || lower.endsWith(".tpp")
                || lower.endsWith(".inl")) {
            return "CPP";
        }
        if (lower.endsWith(".py") || lower.endsWith(".pyw") || lower.endsWith(".pyi")) {
            return "PYTHON";
        }
        return null;
    }

    public List<CodeFinding> analyze(String filePath, String source) throws IOException {
        String language = languageFor(filePath);
        if (language == null) {
            return List.of();
        }

        String safeSource = source == null ? "" : source;
        List<CodeFinding> findings;
        if ("JAVA".equals(language)) {
            findings = analyzeJava(filePath, safeSource);
            addJavaSecurityFindings(findings, filePath, safeSource);
        } else {
            findings = analyzeSource(language, filePath, safeSource);
        }
        for (CodeFinding finding : findings) {
            finding.setLanguage(language);
            finding.setFileName(filePath);
        }
        return findings;
    }


    private void addJavaSecurityFindings(List<CodeFinding> findings, String filePath, String source) {
        addMatches(findings, "JAVA", filePath, source, JAVA_RUNTIME_EXEC,
                "JAVA_OS_COMMAND_EXECUTION", "Runtime.exec is used to invoke an operating-system command (CWE-78).",
                1, "HIGH", "Avoid building shell commands from application data; use a safe process API with fixed arguments and strict input validation.");
        addMatches(findings, "JAVA", filePath, source, JAVA_UNSAFE_DESERIALIZATION,
                "JAVA_UNSAFE_DESERIALIZATION", "Java native deserialization can instantiate attacker-controlled object graphs (CWE-502).",
                1, "HIGH", "Do not deserialize untrusted Java object streams. Prefer a constrained data format and validate types and input size.");
        addMatches(findings, "JAVA", filePath, source, JAVA_WEAK_CRYPTO,
                "JAVA_WEAK_CRYPTOGRAPHY", "MD5 or SHA-1 appears in source and may be used for security-sensitive hashing.",
                1, "MEDIUM", "Use SHA-256 or a modern password-hashing algorithm appropriate to the use case.");
        addMatches(findings, "JAVA", filePath, source, JAVA_TLS_TRUST_ALL,
                "JAVA_TLS_VALIDATION_BYPASS", "A trust-all or permissive hostname-verification pattern may disable TLS identity checks (CWE-295).",
                1, "HIGH", "Use the platform trust store and normal hostname verification; never trust all certificates in production.");
        addMatches(findings, "JAVA", filePath, source, JAVA_SQL_CONCAT,
                "JAVA_POSSIBLE_SQL_INJECTION", "SQL or query text appears to be assembled using string concatenation or formatting (CWE-89).",
                1, "HIGH", "Use prepared statements or parameter binding instead of concatenating untrusted values into query text.");
    }

    private List<CodeFinding> analyzeJava(String filePath, String source) throws IOException {
        Path temporary = Files.createTempFile("codeinsight-java-", ".java");
        try {
            Files.writeString(temporary, source);
            return javaCodeAnalyzer.analyzeFile(temporary.toFile());
        } catch (RuntimeException parseError) {
            CodeFinding parseFinding = finding(
                    "JAVA_PARSE_ERROR",
                    "Java source could not be parsed; remaining Java checks were skipped for this file.",
                    1,
                    "MEDIUM",
                    "Check the syntax near the parser-reported location and rerun the analysis.");
            return new ArrayList<>(List.of(parseFinding));
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private List<CodeFinding> analyzeSource(String language, String filePath, String source) {
        List<CodeFinding> findings = new ArrayList<>();
        String code = maskSource(source, language, true, true);
        String codeWithStrings = maskSource(source, language, true, false);
        String commentsOnly = maskSource(source, language, false, true);

        addCommonFindings(findings, language, filePath, source, code, codeWithStrings, commentsOnly);
        if ("PYTHON".equals(language)) {
            addPythonFindings(findings, filePath, code, codeWithStrings);
        } else {
            addNativeFindings(findings, language, filePath, code, codeWithStrings);
        }
        return findings;
    }

    private void addCommonFindings(
            List<CodeFinding> findings,
            String language,
            String filePath,
            String source,
            String code,
            String codeWithStrings,
            String commentsOnly) {
        String[] lines = source.split("\\R", -1);
        String[] codeLines = code.split("\\R", -1);
        int nonBlank = 0;

        for (int index = 0; index < lines.length; index++) {
            String line = lines[index];
            String codeLine = index < codeLines.length ? codeLines[index] : "";
            if (!line.trim().isEmpty()) {
                nonBlank++;
            }
            if (line.length() > 120 && !codeLine.isBlank()) {
                add(findings, language, filePath, "LONG_LINE",
                        "Source line exceeds 120 characters.",
                        index + 1, "LOW",
                        "Break long expressions into readable lines where practical.");
            }
        }

        Matcher todoMatcher = TODO_MARKER.matcher(commentsOnly);
        while (todoMatcher.find()) {
            add(findings, language, filePath, "TODO_MARKER",
                    "A TODO or FIXME marker remains in a source comment.",
                    lineNumber(source, todoMatcher.start()), "LOW",
                    "Resolve the marker or track it as an owned work item.");
        }

        if (nonBlank > 500) {
            add(findings, language, filePath, "LARGE_SOURCE_FILE",
                    "Source file contains more than 500 non-empty lines.",
                    1, "LOW",
                    "Consider splitting the file into smaller modules with focused responsibilities.");
        }

        addSecretFindings(findings, language, filePath, codeWithStrings);
    }

    private void addPythonFindings(
            List<CodeFinding> findings,
            String filePath,
            String code,
            String codeWithStrings) {
        addMatches(findings, "PYTHON", filePath, code, PYTHON_EXECUTION_CALL,
                "DYNAMIC_CODE_EXECUTION", "Dynamic evaluation can execute attacker-controlled Python (CWE-95).",
                1, "HIGH", "Avoid eval/exec on dynamic input; use explicit parsing or a constrained interpreter.");
        addMatches(findings, "PYTHON", filePath, code, PYTHON_PICKLE_CALL,
                "UNSAFE_DESERIALIZATION", "Pickle can execute code while deserializing untrusted data (CWE-502).",
                1, "HIGH", "Use a data-only format such as JSON for untrusted input.");
        addPythonYamlFindings(findings, filePath, code);
        addPythonSubprocessFindings(findings, filePath, code);
        addPythonSqlFindings(findings, filePath, code, codeWithStrings);
        addMatches(findings, "PYTHON", filePath, code, PYTHON_SHELL_CALL,
                "SHELL_COMMAND_EXECUTION", "Shell commands are invoked directly from Python (CWE-78).",
                1, "HIGH", "Prefer subprocess APIs with an argument list and avoid passing untrusted input to a shell.");
        addMatches(findings, "PYTHON", filePath, code, PYTHON_TLS_DISABLED,
                "TLS_CERTIFICATE_VALIDATION_DISABLED",
                "TLS certificate validation is disabled (CWE-295).",
                1, "HIGH", "Keep certificate validation enabled and configure the trusted certificate authority correctly.");
        addMatches(findings, "PYTHON", filePath, code, PYTHON_WEAK_HASH,
                "WEAK_CRYPTOGRAPHIC_HASH", "MD5 or SHA-1 is used for hashing (CWE-328).",
                1, "MEDIUM", "Use SHA-256 or a stronger modern digest; use a password-hashing algorithm for credentials.");
        addMatches(findings, "PYTHON", filePath, code, PYTHON_INSECURE_TEMP,
                "INSECURE_TEMPORARY_FILE", "tempfile.mktemp() creates a race-prone temporary path (CWE-377).",
                1, "MEDIUM", "Use NamedTemporaryFile or another API that creates the file atomically.");
        addMatches(findings, "PYTHON", filePath, code, PYTHON_LONG_FUNCTION_DEFAULT,
                "MUTABLE_DEFAULT_ARGUMENT",
                "A mutable list, dictionary, or set is used as a function default.",
                1, "MEDIUM", "Use None as the default and create a new mutable value inside the function.");
        addPythonExceptionFindings(findings, filePath, code);

        String[] lines = code.split("\\R", -1);
        for (int index = 0; index < lines.length; index++) {
            Matcher function = PYTHON_FUNCTION.matcher(lines[index]);
            if (function.find() && function.group(1).length() > 30) {
                add(findings, "PYTHON", filePath, "LONG_FUNCTION_NAME",
                        "Python function name is unusually long.",
                        index + 1, "LOW",
                        "Prefer a concise, descriptive snake_case name.");
            }
            if (lines[index].matches("^\\s*pass\\s*$")) {
                add(findings, "PYTHON", filePath, "PASS_STATEMENT",
                        "A pass statement leaves this block without an implementation.",
                        index + 1, "LOW",
                        "Confirm that the intentionally empty block is required.");
            }
            if (lines[index].matches("^\\s*print\\s*\\(.*")) {
                add(findings, "PYTHON", filePath, "DIRECT_PRINT",
                        "Direct print output was detected.",
                        index + 1, "LOW",
                        "Use the logging module for application diagnostics.");
            }
        }

    }

    private void addPythonYamlFindings(List<CodeFinding> findings, String filePath, String code) {
        for (Call call : findCalls(code, PYTHON_YAML_CALL)) {
            if (!call.codeArguments().matches("(?s).*\\b(?:SafeLoader|BaseLoader)\\b.*")) {
                add(findings, "PYTHON", filePath, "UNSAFE_YAML_LOAD",
                        "yaml.load() can construct unsafe objects when used without a safe loader (CWE-502).",
                        lineNumber(code, call.start()), "HIGH",
                        "Use yaml.safe_load() for untrusted YAML or explicitly select SafeLoader.");
            }
        }
    }

    private void addPythonSubprocessFindings(
            List<CodeFinding> findings,
            String filePath,
            String code) {
        for (Call call : findCalls(code, PYTHON_SUBPROCESS_CALL)) {
            if (Pattern.compile("\\bshell\\s*=\\s*True\\b")
                    .matcher(call.codeArguments()).find()) {
                add(findings, "PYTHON", filePath, "SHELL_TRUE_SUBPROCESS",
                        "subprocess is configured to invoke a shell, which can enable command injection (CWE-78).",
                        lineNumber(code, call.start()), "HIGH",
                        "Pass an argument list with shell=False and validate any values derived from users.");
            }
        }
    }

    private void addPythonSqlFindings(
            List<CodeFinding> findings,
            String filePath,
            String code,
            String codeWithStrings) {
        for (Call call : findCalls(code, PYTHON_EXECUTE_CALL)) {
            String argumentsWithoutComments = codeWithStrings.substring(
                    call.argumentsStart(), call.argumentsEnd());
            if (SQL_OPERATION.matcher(argumentsWithoutComments).find()
                    && SQL_INTERPOLATION.matcher(argumentsWithoutComments).find()) {
                add(findings, "PYTHON", filePath, "SQL_QUERY_INTERPOLATION",
                        "SQL text appears to be assembled with string interpolation instead of bound parameters (CWE-89).",
                        lineNumber(code, call.start()), "HIGH",
                        "Use parameterized queries and pass values separately from SQL text.");
            }
        }
    }

    private void addPythonExceptionFindings(List<CodeFinding> findings, String filePath, String code) {
        String[] lines = code.split("\\R", -1);
        for (int index = 0; index < lines.length; index++) {
            Matcher exception = PYTHON_EXCEPTION.matcher(lines[index]);
            if (!exception.find()) {
                continue;
            }
            String trimmed = lines[index].trim();
            if (trimmed.matches("except\\s*:") || trimmed.matches("except\\s+(?:Exception|BaseException)\\b.*")) {
                add(findings, "PYTHON", filePath, "BROAD_EXCEPTION_HANDLER",
                        "A bare or overly broad exception handler can hide unrelated failures.",
                        index + 1, "MEDIUM",
                        "Catch only the exception types this code can recover from.");
            }

            int bodyIndent = indentation(lines[index]);
            for (int next = index + 1; next < lines.length; next++) {
                String nextLine = lines[next];
                if (nextLine.isBlank()) {
                    continue;
                }
                if (indentation(nextLine) <= bodyIndent) {
                    break;
                }
                if (nextLine.trim().equals("pass")) {
                    add(findings, "PYTHON", filePath, "SWALLOWED_EXCEPTION",
                            "The exception handler silently discards the caught failure.",
                            index + 1, "MEDIUM",
                            "Handle the failure, add context to a log, or re-raise it.");
                }
                break;
            }
        }
    }

    private void addNativeFindings(
            List<CodeFinding> findings,
            String language,
            String filePath,
            String code,
            String codeWithStrings) {
        addMatches(findings, language, filePath, code, C_UNSAFE_STRING_CALL,
                "UNSAFE_C_STRING_FUNCTION",
                "An unsafe C string function can write beyond the destination buffer (CWE-120).",
                1, "HIGH",
                "Use length-aware operations and validate destination capacity; prefer safe container abstractions in C++.");
        addMatches(findings, language, filePath, code, C_FORMAT_CALL,
                "UNCONTROLLED_FORMAT_STRING",
                "A non-literal format string can allow format-string attacks (CWE-134).",
                1, "HIGH",
                "Use a constant format string and pass the value as a separate argument.");
        addMatches(findings, language, filePath, codeWithStrings, C_UNBOUNDED_SCAN,
                "UNBOUNDED_STRING_INPUT",
                "A %s conversion without a field width can overflow its destination buffer (CWE-120).",
                1, "HIGH",
                "Set a width smaller than the destination buffer size or use a bounded input API.");
        addMatches(findings, language, filePath, code, C_SHELL_CALL,
                "SHELL_COMMAND_EXECUTION",
                "A shell command is executed from native code (CWE-78).",
                1, "HIGH",
                "Avoid shell execution where possible; otherwise use fixed commands and strictly validate every argument.");
        addMatches(findings, language, filePath, code, C_ALLOCATION_OVERFLOW,
                "ALLOCATION_SIZE_OVERFLOW",
                "An allocation size uses arithmetic that may overflow before allocation (CWE-190).",
                1, "MEDIUM",
                "Check multiplication and addition bounds before calculating allocation sizes.");

        addSecretFindings(findings, language, filePath, codeWithStrings);

        if ("CPP".equals(language)) {
            addMatches(findings, language, filePath, code, CPP_RAW_OWNERSHIP,
                    "RAW_DYNAMIC_ALLOCATION",
                    "Raw new allocation requires manual ownership and cleanup.",
                    1, "LOW",
                    "Prefer RAII containers or smart pointers such as std::vector and std::unique_ptr.");
            addMatches(findings, language, filePath, code, CPP_AUTO_PTR,
                    "DEPRECATED_AUTO_PTR",
                    "std::auto_ptr is deprecated and has unsafe transfer-on-copy ownership.",
                    1, "MEDIUM",
                    "Replace std::auto_ptr with std::unique_ptr or std::shared_ptr as appropriate.");
        }
    }

    private List<Call> findCalls(String code, Pattern callPattern) {
        List<Call> calls = new ArrayList<>();
        Matcher matcher = callPattern.matcher(code);
        int searchFrom = 0;
        while (matcher.find(searchFrom)) {
            int openParen = code.indexOf('(', matcher.start());
            int closeParen = matchingCloseParen(code, openParen);
            if (closeParen < 0) {
                closeParen = code.length();
            }
            calls.add(new Call(
                    matcher.start(),
                    openParen + 1,
                    closeParen,
                    code.substring(openParen + 1, closeParen)));
            searchFrom = Math.max(closeParen + 1, matcher.end());
        }
        return calls;
    }

    private int matchingCloseParen(String source, int openParen) {
        int depth = 0;
        for (int index = openParen; index < source.length(); index++) {
            if (source.charAt(index) == '(') {
                depth++;
            } else if (source.charAt(index) == ')' && --depth == 0) {
                return index;
            }
        }
        return -1;
    }

    private String maskSource(
            String source,
            String language,
            boolean maskComments,
            boolean maskStrings) {
        char[] characters = source.toCharArray();
        boolean python = "PYTHON".equals(language);
        boolean inLineComment = false;
        boolean inBlockComment = false;
        char stringQuote = 0;
        boolean tripleQuoted = false;
        boolean escaped = false;

        for (int index = 0; index < characters.length; index++) {
            char current = characters[index];
            char next = index + 1 < characters.length ? characters[index + 1] : 0;

            if (inLineComment) {
                if (current == '\n' || current == '\r') {
                    inLineComment = false;
                } else if (maskComments) {
                    characters[index] = ' ';
                }
                continue;
            }
            if (inBlockComment) {
                if (current == '*' && next == '/') {
                    if (maskComments) {
                        characters[index] = ' ';
                        characters[index + 1] = ' ';
                    }
                    index++;
                    inBlockComment = false;
                } else if (maskComments && current != '\n' && current != '\r') {
                    characters[index] = ' ';
                }
                continue;
            }
            if (stringQuote != 0) {
                if (maskStrings && current != '\n' && current != '\r') {
                    characters[index] = ' ';
                }
                if (escaped) {
                    escaped = false;
                    continue;
                }
                if (current == '\\') {
                    escaped = true;
                    continue;
                }
                if (tripleQuoted) {
                    if (current == stringQuote
                            && index + 2 < characters.length
                            && characters[index + 1] == stringQuote
                            && characters[index + 2] == stringQuote) {
                        if (maskStrings) {
                            characters[index + 1] = ' ';
                            characters[index + 2] = ' ';
                        }
                        index += 2;
                        stringQuote = 0;
                        tripleQuoted = false;
                    }
                } else if (current == stringQuote) {
                    stringQuote = 0;
                }
                continue;
            }

            if (python && current == '#') {
                inLineComment = true;
            } else if (!python && current == '/' && next == '/') {
                inLineComment = true;
            } else if (!python && current == '/' && next == '*') {
                inBlockComment = true;
                if (maskComments) {
                    characters[index] = ' ';
                    characters[index + 1] = ' ';
                }
                index++;
            } else if (current == '\'' || current == '"') {
                stringQuote = current;
                tripleQuoted = python && index + 2 < characters.length
                        && characters[index + 1] == current
                        && characters[index + 2] == current;
                if (tripleQuoted) {
                    if (maskStrings) {
                        characters[index + 1] = ' ';
                        characters[index + 2] = ' ';
                    }
                    index += 2;
                }
                if (maskStrings && current != '\n' && current != '\r') {
                    characters[index - (tripleQuoted ? 2 : 0)] = ' ';
                }
            }
        }
        return new String(characters);
    }

    private void addMatches(
            List<CodeFinding> findings,
            String language,
            String filePath,
            String searchedSource,
            Pattern pattern,
            String issueType,
            String description,
            int lineOffset,
            String severity,
            String recommendation) {
        Matcher matcher = pattern.matcher(searchedSource);
        while (matcher.find()) {
            add(findings, language, filePath, issueType, description,
                    lineNumber(searchedSource, matcher.start()) + lineOffset - 1,
                    severity, recommendation);
        }
    }

    private void addSecretFindings(
            List<CodeFinding> findings,
            String language,
            String filePath,
            String source) {
        Matcher matcher = HARDCODED_SECRET_CODE.matcher(source);
        while (matcher.find()) {
            if (PLACEHOLDER_SECRET.matcher(matcher.group(1)).matches()) {
                continue;
            }
            add(findings, language, filePath, "HARDCODED_CREDENTIAL",
                    "Potential hardcoded credential in source code (CWE-798).",
                    lineNumber(source, matcher.start()), "HIGH",
                    "Remove the secret from source control, rotate it if it is real, and load it from a secret store or environment.");
        }
    }

    private void add(
            List<CodeFinding> findings,
            String language,
            String filePath,
            String issueType,
            String description,
            int line,
            String severity,
            String recommendation) {
        for (CodeFinding existing : findings) {
            if (issueType.equals(existing.getIssueType())
                    && Integer.valueOf(line).equals(existing.getLineNumber())) {
                return;
            }
        }
        CodeFinding finding = finding(issueType, description, line, severity, recommendation);
        finding.setLanguage(language);
        finding.setFileName(filePath);
        findings.add(finding);
    }

    private CodeFinding finding(
            String issueType,
            String description,
            int line,
            String severity,
            String recommendation) {
        CodeFinding finding = new CodeFinding();
        finding.setIssueType(issueType);
        finding.setDescription(description);
        finding.setLineNumber(line);
        finding.setSeverity(severity);
        finding.setAiRecommendation(recommendation);
        return finding;
    }

    private int lineNumber(String source, int offset) {
        int line = 1;
        for (int index = 0; index < offset && index < source.length(); index++) {
            if (source.charAt(index) == '\n') {
                line++;
            }
        }
        return line;
    }

    private int indentation(String line) {
        int indentation = 0;
        while (indentation < line.length() && Character.isWhitespace(line.charAt(indentation))) {
            indentation++;
        }
        return indentation;
    }

    private record Call(int start, int argumentsStart, int argumentsEnd, String codeArguments) {
    }
}
