package com.dgb.cloudbox.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Handle access denied through the authorization process.
 *
 * @author Iara Santos
 */
@ResponseStatus(HttpStatus.FORBIDDEN)
public class VmAccessDeniedException extends RuntimeException {
    public VmAccessDeniedException(String ex) { super(ex); }
}
