package org.delcom.ifs25023springbootcashflow.domain.exception;

/** Exception dasar seluruh kesalahan bisnis (checked). */
public class DomainException extends Exception {
    public DomainException(String message) {
        super(message);
    }
}
