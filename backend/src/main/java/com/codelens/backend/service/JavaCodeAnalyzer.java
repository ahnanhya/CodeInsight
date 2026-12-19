
package com.codelens.backend.service;

// Java and Spring imports
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;

import com.codelens.backend.entity.CodeFinding;
import com.github.javaparser.StaticJavaParser;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.body.VariableDeclarator;
import com.github.javaparser.ast.expr.DoubleLiteralExpr;
import com.github.javaparser.ast.expr.IntegerLiteralExpr;
import com.github.javaparser.ast.expr.LongLiteralExpr;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.expr.NameExpr;
import com.github.javaparser.ast.stmt.CatchClause;
import com.github.javaparser.ast.stmt.DoStmt;
import com.github.javaparser.ast.stmt.ForEachStmt;
import com.github.javaparser.ast.stmt.ForStmt;
import com.github.javaparser.ast.stmt.IfStmt;
import com.github.javaparser.ast.stmt.Statement;
import com.github.javaparser.ast.stmt.SwitchStmt;
import com.github.javaparser.ast.stmt.SynchronizedStmt;
import com.github.javaparser.ast.stmt.TryStmt;
import com.github.javaparser.ast.stmt.WhileStmt;

@Service
public class JavaCodeAnalyzer {

    public List<CodeFinding> analyzeFile(File javaFile)
            throws IOException {

        List<CodeFinding> findings = new ArrayList<>();

        CompilationUnit compilationUnit =
                StaticJavaParser.parse(javaFile);

        // 1. Detect empty catch blocks
        List<CatchClause> catchClauses =
                compilationUnit.findAll(CatchClause.class);

        for (CatchClause catchClause : catchClauses) {

            if (catchClause.getBody().getStatements().isEmpty()) {

                addFinding(findings, javaFile,
                        "EMPTY_CATCH_BLOCK",
                        "Empty catch block detected in Java code.",
                        catchClause.getBegin()
                                .map(position -> position.line)
                                .orElse(0),
                        "MEDIUM",
                        "Use proper exception handling or logging.");
            }
        }

        // 2. Detect long methods
        List<MethodDeclaration> methods =
                compilationUnit.findAll(MethodDeclaration.class);

        for (MethodDeclaration method : methods) {

            int startLine = method.getBegin()
                    .map(position -> position.line)
                    .orElse(0);

            int endLine = method.getEnd()
                    .map(position -> position.line)
                    .orElse(0);

            int methodLength = endLine - startLine + 1;

            if (methodLength > 30) {

                addFinding(findings, javaFile,
                        "LONG_METHOD",
                        "Long method detected. Method contains more than 30 lines.",
                        startLine,
                        "MEDIUM",
                        "Break the method into smaller methods with clear responsibilities.");
            }
        }

        // 3. Detect poor variable naming
        List<VariableDeclarator> variables =
                compilationUnit.findAll(VariableDeclarator.class);

        for (VariableDeclarator variable : variables) {

            String name = variable.getNameAsString();

            boolean validName =
                    Pattern.matches("[a-z][a-zA-Z0-9]*", name);

            boolean poorName =
                    name.matches("x|y|z|tmp|temp|foo|bar|data|obj|val");

            if (!validName || poorName) {

                int line = variable.getBegin()
                        .map(position -> position.line)
                        .orElse(0);

                addFinding(findings, javaFile,
                        "POOR_VARIABLE_NAMING",
                        "Variable has a potentially unclear or non-standard name: " + name,
                        line,
                        "LOW",
                        "Use a meaningful variable name following Java naming conventions.");
            }
        }

        // 4. Detect poor method naming
        for (MethodDeclaration method : methods) {

            String name = method.getNameAsString();

            boolean validName =
                    Pattern.matches("[a-z][a-zA-Z0-9]*", name);

            if (!validName) {

                int line = method.getBegin()
                        .map(position -> position.line)
                        .orElse(0);

                addFinding(findings, javaFile,
                        "POOR_METHOD_NAMING",
                        "Method name does not follow standard Java naming conventions: " + name,
                        line,
                        "LOW",
                        "Use a meaningful method name written in lower camelCase.");
            }
        }

        // 5. Detect empty methods
        for (MethodDeclaration method : methods) {

            if (method.getBody().isPresent()
                    && method.getBody().get().getStatements().isEmpty()) {

                int line = method.getBegin()
                        .map(position -> position.line)
                        .orElse(0);

                addFinding(findings, javaFile,
                        "EMPTY_METHOD",
                        "Empty method detected: " + method.getNameAsString(),
                        line,
                        "MEDIUM",
                        "Implement the method or remove it if it is unnecessary.");
            }
        }

        // 6. Detect magic numbers
        List<IntegerLiteralExpr> integerLiterals =
                compilationUnit.findAll(IntegerLiteralExpr.class);

        for (IntegerLiteralExpr literal : integerLiterals) {

            String value = literal.getValue()
                    .replace("_", "");

            if (!value.equals("0") && !value.equals("1")) {

                int line = literal.getBegin()
                        .map(position -> position.line)
                        .orElse(0);

                addFinding(findings, javaFile,
                        "MAGIC_NUMBER",
                        "Unexplained numeric value detected: " + value,
                        line,
                        "LOW",
                        "Replace unexplained numeric values with named constants where appropriate.");
            }
        }

        List<LongLiteralExpr> longLiterals =
                compilationUnit.findAll(LongLiteralExpr.class);

        for (LongLiteralExpr literal : longLiterals) {

            String value = literal.getValue()
                    .replace("_", "")
                    .replaceAll("[lL]$", "");

            if (!value.equals("0") && !value.equals("1")) {

                int line = literal.getBegin()
                        .map(position -> position.line)
                        .orElse(0);

                addFinding(findings, javaFile,
                        "MAGIC_NUMBER",
                        "Unexplained numeric value detected: " + value,
                        line,
                        "LOW",
                        "Replace unexplained numeric values with named constants where appropriate.");
            }
        }

        List<DoubleLiteralExpr> doubleLiterals =
                compilationUnit.findAll(DoubleLiteralExpr.class);

        for (DoubleLiteralExpr literal : doubleLiterals) {

            String value = literal.getValue()
                    .replace("_", "")
                    .toLowerCase();

            if (!value.equals("0.0") && !value.equals("1.0")) {

                int line = literal.getBegin()
                        .map(position -> position.line)
                        .orElse(0);

                addFinding(findings, javaFile,
                        "MAGIC_NUMBER",
                        "Unexplained decimal value detected: " + value,
                        line,
                        "LOW",
                        "Replace unexplained numeric values with named constants where appropriate.");
            }
        }

        // 7. Detect too many method parameters
        for (MethodDeclaration method : methods) {

            int parameterCount = method.getParameters().size();

            if (parameterCount > 5) {

                int line = method.getBegin()
                        .map(position -> position.line)
                        .orElse(0);

                addFinding(findings, javaFile,
                        "TOO_MANY_PARAMETERS",
                        "Method has " + parameterCount + " parameters. Maximum allowed is 5.",
                        line,
                        "MEDIUM",
                        "Reduce the number of parameters or group related values into an object.");
            }
        }

        // 8. Detect duplicate method code
        for (int i = 0; i < methods.size(); i++) {

            MethodDeclaration firstMethod = methods.get(i);

            if (!firstMethod.getBody().isPresent()) {
                continue;
            }

            String firstBody =
                    firstMethod.getBody().get().toString()
                            .replaceAll("\\s+", " ");

            int statementCount =
                    firstMethod.getBody().get().getStatements().size();

            if (statementCount < 3) {
                continue;
            }

            for (int j = i + 1; j < methods.size(); j++) {

                MethodDeclaration secondMethod = methods.get(j);

                if (!secondMethod.getBody().isPresent()) {
                    continue;
                }

                String secondBody =
                        secondMethod.getBody().get().toString()
                                .replaceAll("\\s+", " ");

                if (firstBody.equals(secondBody)) {

                    int line = secondMethod.getBegin()
                            .map(position -> position.line)
                            .orElse(0);

                    addFinding(findings, javaFile,
                            "DUPLICATE_CODE",
                            "Duplicate method code detected in method: "
                                    + secondMethod.getNameAsString(),
                            line,
                            "MEDIUM",
                            "Reuse the existing method instead of repeating the same code.");
                }
            }
        }

        // 9. Detect unused local variables
        List<NameExpr> nameExpressions =
                compilationUnit.findAll(NameExpr.class);

        for (VariableDeclarator variable : variables) {

            // Only check local variables, not class fields
            if (!variable.getParentNode().isPresent()
                    || !variable.getParentNode().get()
                            .getClass().getSimpleName()
                            .equals("VariableDeclarationExpr")) {
                continue;
            }

            String variableName = variable.getNameAsString();

            int usageCount = 0;

            for (NameExpr expression : nameExpressions) {

                if (expression.getNameAsString().equals(variableName)) {
                    usageCount++;
                }
            }

            if (usageCount == 0) {

                int line = variable.getBegin()
                        .map(position -> position.line)
                        .orElse(0);

                addFinding(findings, javaFile,
                        "UNUSED_VARIABLE",
                        "Local variable is declared but never used: " + variableName,
                        line,
                        "MEDIUM",
                        "Remove the unused variable or use it where required.");
            }
        }

        // 10. Detect deep nesting
        
        // 10. Detect deep nesting
        List<Statement> statements =
                compilationUnit.findAll(Statement.class);

        for (Statement statement : statements) {

            // Check only control structures
            if (!(statement instanceof IfStmt
                    || statement instanceof ForStmt
                    || statement instanceof ForEachStmt
                    || statement instanceof WhileStmt
                    || statement instanceof DoStmt)) {
                continue;
            }

            // Count the current control structure
            // as nesting level 1
            int nestingDepth = 1;

            Node current =
                    statement.getParentNode().orElse(null);

            // Count parent control structures
            while (current != null) {

                if (current instanceof IfStmt
                        || current instanceof ForStmt
                        || current instanceof ForEachStmt
                        || current instanceof WhileStmt
                        || current instanceof DoStmt
                        || current instanceof SwitchStmt
                        || current instanceof TryStmt
                        || current instanceof SynchronizedStmt) {

                    nestingDepth++;
                }

                current = current.getParentNode().orElse(null);
            }

            // Report nesting depth greater than 3
            if (nestingDepth > 3) {

                int line = statement.getBegin()
                        .map(position -> position.line)
                        .orElse(0);

                addFinding(findings, javaFile,
                        "DEEP_NESTING",
                        "Deeply nested control structures detected. Nesting depth: "
                                + nestingDepth,
                        line,
                        "MEDIUM",
                        "Reduce nesting by extracting logic into smaller methods or using early returns.");
            }
        }
                // 11. Detect possible hardcoded credentials
        for (VariableDeclarator variable : variables) {

            String variableName = variable.getNameAsString();

            boolean sensitiveName = variableName.matches(
                    "(?i).*(password|passwd|secret|token|api.?key|access.?key).*"
            );

            if (sensitiveName
                    && variable.getInitializer().isPresent()
                    && variable.getInitializer().get().isStringLiteralExpr()) {

                String value = variable.getInitializer()
                        .get().asStringLiteralExpr().asString();

                if (!value.trim().isEmpty()) {

                    int line = variable.getBegin()
                            .map(position -> position.line)
                            .orElse(0);

                    addFinding(findings, javaFile,
                            "POSSIBLE_HARDCODED_CREDENTIAL",
                            "A sensitive variable appears to contain a hardcoded string value.",
                            line,
                            "HIGH",
                            "Do not store passwords, tokens or API keys directly in source code. Use environment variables or a secure secrets manager.");
                }
            }
        }

        // 12. Detect empty finally blocks
        List<TryStmt> tryStatements =
                compilationUnit.findAll(TryStmt.class);

        for (TryStmt tryStatement : tryStatements) {

            if (tryStatement.getFinallyBlock().isPresent()
                    && tryStatement.getFinallyBlock().get()
                            .getStatements().isEmpty()) {

                int line = tryStatement.getFinallyBlock().get()
                        .getBegin()
                        .map(position -> position.line)
                        .orElse(0);

                addFinding(findings, javaFile,
                        "EMPTY_FINALLY_BLOCK",
                        "An empty finally block was detected.",
                        line,
                        "LOW",
                        "Remove the unnecessary finally block or add the required cleanup logic.");
            }
        }

        // 13. Detect direct console output
        List<MethodCallExpr> methodCalls =
                compilationUnit.findAll(MethodCallExpr.class);

        for (MethodCallExpr methodCall : methodCalls) {

            String methodName = methodCall.getNameAsString();

            String scope = methodCall.getScope()
                    .map(Object::toString)
                    .orElse("");

            boolean consoleOutput =
                    (methodName.equals("println")
                            || methodName.equals("print"))
                    && (scope.equals("System.out")
                            || scope.equals("System.err"));

            if (consoleOutput) {

                int line = methodCall.getBegin()
                        .map(position -> position.line)
                        .orElse(0);

                addFinding(findings, javaFile,
                        "DIRECT_CONSOLE_OUTPUT",
                        "Direct console output using " + scope + " was detected.",
                        line,
                        "LOW",
                        "Consider using a logging framework such as SLF4J instead of direct console output.");
            }
        }

        // 14. Detect oversized classes
        List<ClassOrInterfaceDeclaration> classes =
                compilationUnit.findAll(ClassOrInterfaceDeclaration.class);

        for (ClassOrInterfaceDeclaration classDeclaration : classes) {

            int startLine = classDeclaration.getBegin()
                    .map(position -> position.line)
                    .orElse(0);

            int endLine = classDeclaration.getEnd()
                    .map(position -> position.line)
                    .orElse(0);

            int classLength = endLine - startLine + 1;

            if (classLength > 300) {

                addFinding(findings, javaFile,
                        "OVERSIZED_CLASS",
                        "Class " + classDeclaration.getNameAsString()
                                + " contains more than 300 lines.",
                        startLine,
                        "MEDIUM",
                        "Consider splitting the class into smaller classes with separate responsibilities.");
            }
        }

        return findings;
    }

    // Common method to create and add code findings
    private void addFinding(
            List<CodeFinding> findings,
            File javaFile,
            String issueType,
            String description,
            Integer lineNumber,
            String severity,
            String recommendation) {

        CodeFinding finding = new CodeFinding();

        finding.setIssueType(issueType);
        finding.setDescription(description);
        finding.setFileName(javaFile.getName());
        finding.setLineNumber(lineNumber);
        finding.setSeverity(severity);
        finding.setAiRecommendation(recommendation);

        findings.add(finding);
    }
}
