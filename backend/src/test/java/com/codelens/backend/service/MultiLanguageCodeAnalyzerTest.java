package com.codelens.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import com.codelens.backend.entity.CodeFinding;

class MultiLanguageCodeAnalyzerTest {

    private final MultiLanguageCodeAnalyzer analyzer =
            new MultiLanguageCodeAnalyzer(mock(JavaCodeAnalyzer.class));

    @Test
    void findsPythonSecurityIssuesAndIgnoresCommentsAndSafePatterns() throws Exception {
        String source = """
                # eval(user_input) and subprocess.run(cmd, shell=True)
                eval(user_input)
                cursor.execute(f"SELECT * FROM users WHERE id={user_id}")
                cursor.execute("SELECT * FROM users WHERE id = ?", (user_id,))
                pickle.loads(payload)
                subprocess.run(command, shell=True)
                yaml.load(payload)
                yaml.load(payload, Loader=yaml.SafeLoader)
                requests.get(url, verify=False)
                password = "real-secret-value"
                """;

        List<CodeFinding> findings = analyzer.analyze("src/service.py", source);
        Set<String> types = issueTypes(findings);

        assertThat(types).contains(
                "DYNAMIC_CODE_EXECUTION",
                "SQL_QUERY_INTERPOLATION",
                "UNSAFE_DESERIALIZATION",
                "SHELL_TRUE_SUBPROCESS",
                "UNSAFE_YAML_LOAD",
                "TLS_CERTIFICATE_VALIDATION_DISABLED",
                "HARDCODED_CREDENTIAL");
        assertThat(findings)
                .filteredOn(finding -> "SQL_QUERY_INTERPOLATION".equals(finding.getIssueType()))
                .singleElement()
                .satisfies(finding -> assertThat(finding.getLineNumber()).isEqualTo(3));
        assertThat(findings)
                .filteredOn(finding -> "UNSAFE_YAML_LOAD".equals(finding.getIssueType()))
                .singleElement()
                .satisfies(finding -> assertThat(finding.getLineNumber()).isEqualTo(7));
        assertThat(findings)
                .filteredOn(finding -> "DYNAMIC_CODE_EXECUTION".equals(finding.getIssueType()))
                .singleElement()
                .satisfies(finding -> assertThat(finding.getLineNumber()).isEqualTo(2));
    }

    @Test
    void findsNativeMemoryAndFormatStringRisks() throws Exception {
        String source = """
                #include <stdio.h>
                void handle(char *destination, char *source, char *format, int count) {
                    strcpy(destination, source);
                    printf(format);
                    scanf("%s", destination);
                    malloc(count * sizeof(char));
                    system(source);
                }
                """;

        List<CodeFinding> findings = analyzer.analyze("src/unsafe.c", source);

        assertThat(issueTypes(findings)).contains(
                "UNSAFE_C_STRING_FUNCTION",
                "UNCONTROLLED_FORMAT_STRING",
                "UNBOUNDED_STRING_INPUT",
                "ALLOCATION_SIZE_OVERFLOW",
                "SHELL_COMMAND_EXECUTION");
        assertThat(findings).allSatisfy(finding -> {
            assertThat(finding.getLanguage()).isEqualTo("C");
            assertThat(finding.getFileName()).isEqualTo("src/unsafe.c");
            assertThat(finding.getLineNumber()).isPositive();
            assertThat(finding.getSeverity()).isIn("HIGH", "MEDIUM", "LOW");
        });
    }

    @Test
    void detectsCppRawOwnershipAndDeprecatedSmartPointer() throws Exception {
        List<CodeFinding> findings = analyzer.analyze(
                "src/legacy.cpp",
                "std::auto_ptr<int> oldPointer(new int(3));\n");

        assertThat(issueTypes(findings)).contains(
                "RAW_DYNAMIC_ALLOCATION",
                "DEPRECATED_AUTO_PTR");
        assertThat(findings).allSatisfy(finding ->
                assertThat(finding.getLanguage()).isEqualTo("CPP"));
    }

    @Test
    void supportsCommonCppExtensionsIncludingUppercaseSourceFiles() {
        assertThat(analyzer.languageFor("src/legacy.C")).isEqualTo("CPP");
        assertThat(analyzer.languageFor("include/library.hpp")).isEqualTo("CPP");
        assertThat(analyzer.languageFor("src/stubs.pyi")).isEqualTo("PYTHON");
        assertThat(analyzer.languageFor("src/lexer.c")).isEqualTo("C");
        assertThat(analyzer.languageFor("src/service.py")).isEqualTo("PYTHON");
    }

    @Test
    void ignoresDangerousTextInsidePythonCommentsAndStrings() throws Exception {
        String source = """
                # pickle.loads(payload)
                example = "eval(user_input)"
                query = "SELECT * FROM users WHERE id = ?"
                cursor.execute(query, (user_id,))
                """;

        assertThat(analyzer.analyze("src/safe.py", source))
                .extracting(CodeFinding::getIssueType)
                .doesNotContain(
                        "UNSAFE_DESERIALIZATION",
                        "DYNAMIC_CODE_EXECUTION",
                        "SQL_QUERY_INTERPOLATION");
    }

    @Test
    void ignoresNativeCommentsStringsAndBoundedFormattedInput() throws Exception {
        String source = """
                // strcpy(destination, source);
                const char *example = "strcpy(destination, source);";
                printf("%s", format);
                scanf("%31s", destination);
                """;

        assertThat(analyzer.analyze("src/safe.c", source))
                .extracting(CodeFinding::getIssueType)
                .doesNotContain(
                        "UNSAFE_C_STRING_FUNCTION",
                        "UNCONTROLLED_FORMAT_STRING",
                        "UNBOUNDED_STRING_INPUT");
    }

    private Set<String> issueTypes(List<CodeFinding> findings) {
        return findings.stream()
                .map(CodeFinding::getIssueType)
                .collect(Collectors.toSet());
    }
}
