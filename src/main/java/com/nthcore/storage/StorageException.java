package com.nthcore.storage;

/** Erreur de stockage : le detail est journalise par la couche Database. */
public final class StorageException extends RuntimeException {

    public StorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
