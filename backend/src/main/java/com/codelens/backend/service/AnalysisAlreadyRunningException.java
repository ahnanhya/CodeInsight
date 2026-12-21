package com.codelens.backend.service;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.CONFLICT)
public class AnalysisAlreadyRunningException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public AnalysisAlreadyRunningException(String message) {
        super(message);
    }
}
