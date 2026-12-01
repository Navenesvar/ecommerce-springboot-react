package com.project.ecommerce.exception;

public class DuplicateEmailException extends ConflictException {

    public DuplicateEmailException() {
        super("An account with this email already exists");
    }
}
