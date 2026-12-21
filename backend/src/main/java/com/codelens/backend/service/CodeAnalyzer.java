package com.codelens.backend.service;

import java.io.IOException;
import java.util.List;

import com.codelens.backend.entity.CodeFinding;

/** Common contract for language-specific source analysers. */
public interface CodeAnalyzer {
    boolean supports(String filePath);
    List<CodeFinding> analyze(String filePath, String source) throws IOException;
}
