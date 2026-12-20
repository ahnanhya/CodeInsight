package com.codelens.backend.service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import com.codelens.backend.entity.CodeFinding;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Runs source-only analyzers against a generated, controlled Maven project.
 * The pull request's own pom.xml and build scripts are deliberately never executed.
 */
@Service
public class StaticAnalysisToolService {

    private static final String CHECKSTYLE_CONFIG = """
            <?xml version="1.0" encoding="UTF-8"?>
            <!DOCTYPE module PUBLIC "-//Checkstyle//DTD Checkstyle Configuration 1.3//EN"
                    "https://checkstyle.org/dtds/configuration_1_3.dtd">
            <module name="Checker">
                <property name="charset" value="UTF-8"/>
                <module name="LineLength">
                    <property name="fileExtensions" value="java"/>
                    <property name="max" value="120"/>
                </module>
                <module name="TreeWalker">
                    <module name="AvoidStarImport"/>
                    <module name="NeedBraces"/>
                    <module name="EmptyCatchBlock"/>
                    <module name="MethodLength"><property name="max" value="60"/></module>
                    <module name="ParameterNumber"><property name="max" value="7"/></module>
                    <module name="CyclomaticComplexity"><property name="max" value="10"/></module>
                </module>
            </module>
            """;

    private static final String ANALYSIS_POM = """
            <?xml version="1.0" encoding="UTF-8"?>
            <project xmlns="http://maven.apache.org/POM/4.0.0"
                     xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
                     xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 https://maven.apache.org/xsd/maven-4.0.0.xsd">
              <modelVersion>4.0.0</modelVersion>
              <groupId>com.codelens.analysis</groupId>
              <artifactId>pull-request-source-analysis</artifactId>
              <version>1.0.0</version>
              <properties><project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>
                <maven.compiler.release>25</maven.compiler.release>
              </properties>
              <build>
                <sourceDirectory>${project.basedir}/src/main/java</sourceDirectory>
                <plugins>
                  <plugin>
                    <groupId>org.apache.maven.plugins</groupId><artifactId>maven-pmd-plugin</artifactId><version>3.28.0</version>
                    <configuration><targetJdk>25</targetJdk><failOnViolation>false</failOnViolation>
                      <includeTests>false</includeTests><outputEncoding>UTF-8</outputEncoding></configuration>
                  </plugin>
                  <plugin>
                    <groupId>org.apache.maven.plugins</groupId><artifactId>maven-checkstyle-plugin</artifactId><version>3.6.0</version>
                    <configuration><configLocation>${project.basedir}/config/checkstyle/checkstyle.xml</configLocation>
                      <consoleOutput>false</consoleOutput><failOnViolation>false</failOnViolation>
                      <outputFile>${project.build.directory}/checkstyle-result.xml</outputFile>
                      <outputFileFormat>xml</outputFileFormat></configuration>
                    <dependencies><dependency><groupId>com.puppycrawl.tools</groupId>
                      <artifactId>checkstyle</artifactId><version>14.5.0</version></dependency></dependencies>
                  </plugin>
                </plugins>
              </build>
            </project>
            """;

    private final Path backendDirectory;
    private final long timeoutSeconds;

    public StaticAnalysisToolService(
            @Value("${codelens.analysis.backend-directory:}") String configuredBackendDirectory,
            @Value("${codelens.analysis.timeout-seconds:180}") long timeoutSeconds) {
        String workingDirectory = System.getProperty("user.dir");
        this.backendDirectory = configuredBackendDirectory == null || configuredBackendDirectory.isBlank()
                ? Path.of(workingDirectory).toAbsolutePath().normalize()
                : Path.of(configuredBackendDirectory).toAbsolutePath().normalize();
        this.timeoutSeconds = Math.max(30, timeoutSeconds);
    }

    public List<CodeFinding> analyzeJavaSources(Map<String, String> javaSources)
            throws IOException, InterruptedException {
        List<CodeFinding> findings = new ArrayList<>();
        if (javaSources == null || javaSources.isEmpty()) {
            return findings;
        }

        Path workspace = Files.createTempDirectory("codelens-source-analysis-");
        try {
            Path sourceRoot = workspace.resolve("src/main/java");
            Path configFile = workspace.resolve("config/checkstyle/checkstyle.xml");
            Files.createDirectories(sourceRoot);
            Files.createDirectories(configFile.getParent());
            Files.writeString(configFile, CHECKSTYLE_CONFIG, StandardCharsets.UTF_8);
            Files.writeString(workspace.resolve("pom.xml"), ANALYSIS_POM, StandardCharsets.UTF_8);

            for (Map.Entry<String, String> entry : javaSources.entrySet()) {
                String relativeName = entry.getKey().replace('\\', '/');
                Path destination = sourceRoot.resolve(relativeName).normalize();
                if (!destination.startsWith(sourceRoot) || !relativeName.endsWith(".java")) {
                    continue;
                }
                Files.createDirectories(destination.getParent());
                Files.writeString(destination, entry.getValue(), StandardCharsets.UTF_8);
            }

            runSourceAnalyzers(workspace);
            Path pmdReport = workspace.resolve("target/pmd.xml");
            Path checkstyleReport = workspace.resolve("target/checkstyle-result.xml");
            if (Files.exists(pmdReport)) {
                findings.addAll(parsePmdReport(pmdReport, sourceRoot));
            }
            if (Files.exists(checkstyleReport)) {
                findings.addAll(parseCheckstyleReport(checkstyleReport, sourceRoot));
            }

            // Semgrep scans source files directly; it does not need a Maven build or Java bytecode.
            Path semgrepReport = workspace.resolve("semgrep-results.json");
            runSemgrep(sourceRoot, semgrepReport, workspace.resolve("semgrep.log"));
            if (Files.exists(semgrepReport)) {
                findings.addAll(parseSemgrepReport(semgrepReport, sourceRoot));
            }
            return findings;
        } finally {
            deleteDirectory(workspace);
        }
    }

    private void runSourceAnalyzers(Path workspace) throws IOException, InterruptedException {
        boolean windows = System.getProperty("os.name").toLowerCase().contains("win");
        Path wrapper = backendDirectory.resolve(windows ? "mvnw.cmd" : "mvnw");
        List<String> command = new ArrayList<>();
        if (windows) {
            command.add("cmd.exe");
            command.add("/c");
            command.add(wrapper.toString());
        } else {
            command.add(wrapper.toString());
        }
        command.add("-B");
        command.add("-ntp");
        command.add("-f");
        command.add(workspace.resolve("pom.xml").toString());
        command.add("pmd:pmd");
        command.add("checkstyle:checkstyle");

        Process process = new ProcessBuilder(command)
                .directory(backendDirectory.toFile())
                .redirectErrorStream(true)
                .redirectOutput(workspace.resolve("analysis-tools.log").toFile())
                .start();
        boolean finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS);
        if (!finished) {
            process.destroyForcibly();
            throw new IOException("PMD/Checkstyle exceeded the " + timeoutSeconds + " second analysis limit.");
        }
        if (process.exitValue() != 0) {
            String log = Files.exists(workspace.resolve("analysis-tools.log"))
                    ? Files.readString(workspace.resolve("analysis-tools.log")) : "No Maven output was captured.";
            throw new IOException("PMD/Checkstyle could not complete. Maven output: " + tail(log, 5000));
        }
    }


    private void runSemgrep(Path sourceRoot, Path report, Path logFile)
            throws IOException, InterruptedException {
        String executable = System.getenv().getOrDefault("SEMGREP_COMMAND", "semgrep");
        List<String> command = new ArrayList<>();
        command.add(executable);
        command.add("scan");
        command.add("--config=auto");
        command.add("--json");
        command.add("--metrics=off");
        command.add("--quiet");
        command.add(sourceRoot.toString());

        Process process;
        try {
            process = new ProcessBuilder(command)
                    .directory(sourceRoot.getParent().getParent().getParent().toFile())
                    .redirectOutput(report.toFile())
                    .redirectError(logFile.toFile())
                    .start();
        } catch (IOException startError) {
            throw new IOException("Could not start Semgrep. Confirm that 'semgrep' is installed and available on PATH. "
                    + "You can set SEMGREP_COMMAND to the full path of semgrep.exe.", startError);
        }

        boolean finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS);
        if (!finished) {
            process.destroyForcibly();
            throw new IOException("Semgrep exceeded the " + timeoutSeconds + " second analysis limit.");
        }
        // Semgrep can use exit code 1 when findings are configured as errors. The JSON report is authoritative.
        if (process.exitValue() != 0 && process.exitValue() != 1) {
            String log = Files.exists(logFile) ? Files.readString(logFile) : "No Semgrep output was captured.";
            throw new IOException("Semgrep could not complete. Output: " + tail(log, 5000));
        }
        if (!Files.exists(report) || Files.size(report) == 0) {
            String log = Files.exists(logFile) ? Files.readString(logFile) : "No Semgrep output was captured.";
            throw new IOException("Semgrep did not produce a JSON report. Output: " + tail(log, 5000));
        }
    }

    private List<CodeFinding> parseSemgrepReport(Path report, Path sourceRoot) throws IOException {
        List<CodeFinding> results = new ArrayList<>();
        JsonNode root = new ObjectMapper().readTree(report.toFile());
        JsonNode resultNodes = root.path("results");
        if (!resultNodes.isArray()) {
            throw new IOException("Semgrep JSON report does not contain a results array.");
        }

        for (JsonNode result : resultNodes) {
            String checkId = result.path("check_id").asText("UNKNOWN_RULE");
            String reportPath = result.path("path").asText("");
            JsonNode start = result.path("start");
            JsonNode extra = result.path("extra");
            String message = extra.path("message").asText("Semgrep detected a potential issue.");
            String severity = extra.path("severity").asText("INFO");
            String mappedSeverity = switch (severity.toUpperCase()) {
                case "ERROR" -> "HIGH";
                case "WARNING" -> "MEDIUM";
                default -> "LOW";
            };
            results.add(finding("SEMGREP_" + safeType(checkId), message,
                    relativeFile(reportPath, sourceRoot), start.path("line").asInt(0), mappedSeverity,
                    "Review Semgrep rule '" + checkId + "'. Check the finding's explanation and update the Java source if needed."));
        }
        return results;
    }

    private List<CodeFinding> parsePmdReport(Path report, Path sourceRoot) throws IOException {
        List<CodeFinding> results = new ArrayList<>();
        Document document = readXml(report);
        NodeList files = document.getElementsByTagName("file");
        for (int i = 0; i < files.getLength(); i++) {
            Element file = (Element) files.item(i);
            NodeList violations = file.getElementsByTagName("violation");
            for (int j = 0; j < violations.getLength(); j++) {
                Element violation = (Element) violations.item(j);
                int priority = parseInt(violation.getAttribute("priority"), 3);
                String rule = violation.getAttribute("rule");
                String ruleset = violation.getAttribute("ruleset");
                String description = violation.getTextContent().trim();
                results.add(finding("PMD_" + safeType(rule), description,
                        relativeFile(file.getAttribute("name"), sourceRoot),
                        parseInt(violation.getAttribute("beginline"), 0),
                        priority <= 2 ? "HIGH" : priority == 3 ? "MEDIUM" : "LOW",
                        "Review the PMD rule " + rule + " (" + ruleset + ") and update the code accordingly."));
            }
        }
        return results;
    }

    private List<CodeFinding> parseCheckstyleReport(Path report, Path sourceRoot) throws IOException {
        List<CodeFinding> results = new ArrayList<>();
        Document document = readXml(report);
        NodeList files = document.getElementsByTagName("file");
        for (int i = 0; i < files.getLength(); i++) {
            Element file = (Element) files.item(i);
            NodeList errors = file.getElementsByTagName("error");
            for (int j = 0; j < errors.getLength(); j++) {
                Element error = (Element) errors.item(j);
                String source = error.getAttribute("source");
                String shortRule = source.contains(".") ? source.substring(source.lastIndexOf('.') + 1) : source;
                String severity = error.getAttribute("severity");
                String mappedSeverity = "error".equalsIgnoreCase(severity) ? "MEDIUM"
                        : "warning".equalsIgnoreCase(severity) ? "LOW" : "LOW";
                results.add(finding("CHECKSTYLE_" + safeType(shortRule), error.getAttribute("message"),
                        relativeFile(file.getAttribute("name"), sourceRoot),
                        parseInt(error.getAttribute("line"), 0), mappedSeverity,
                        "Follow the Checkstyle " + shortRule + " rule and the project's Java style configuration."));
            }
        }
        return results;
    }

    private Document readXml(Path file) throws IOException {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            return factory.newDocumentBuilder().parse(file.toFile());
        } catch (Exception exception) {
            throw new IOException("Could not parse analyzer report " + file.getFileName(), exception);
        }
    }

    private CodeFinding finding(String type, String description, String fileName,
                                int line, String severity, String recommendation) {
        CodeFinding finding = new CodeFinding();
        finding.setIssueType(type);
        finding.setDescription(description);
        finding.setFileName(fileName);
        finding.setLineNumber(line);
        finding.setSeverity(severity);
        finding.setAiRecommendation(recommendation);
        return finding;
    }

    private String relativeFile(String reportPath, Path sourceRoot) {
        try {
            Path reported = Path.of(reportPath).toAbsolutePath().normalize();
            if (reported.startsWith(sourceRoot.toAbsolutePath().normalize())) {
                return sourceRoot.toAbsolutePath().normalize().relativize(reported).toString().replace('\\', '/');
            }
        } catch (Exception ignored) {
            // Fall back to the report's final path component when the analyzer emits a non-local path.
        }
        return Path.of(reportPath).getFileName().toString();
    }

    private int parseInt(String value, int fallback) {
        try { return Integer.parseInt(value); } catch (NumberFormatException ignored) { return fallback; }
    }

    private String safeType(String value) {
        return value == null ? "UNKNOWN" : value.replaceAll("[^A-Za-z0-9_]+", "_").toUpperCase();
    }

    private String tail(String value, int maxLength) {
        return value.length() <= maxLength ? value : value.substring(value.length() - maxLength);
    }

    private void deleteDirectory(Path directory) {
        if (directory == null || !Files.exists(directory)) return;
        try (var paths = Files.walk(directory)) {
            paths.sorted((left, right) -> right.compareTo(left)).forEach(path -> {
                try { Files.deleteIfExists(path); } catch (IOException ignored) { path.toFile().deleteOnExit(); }
            });
        } catch (IOException ignored) {
            directory.toFile().deleteOnExit();
        }
    }
}
