package com.nico.sms2pdf.update;

/** Une mise à jour impossible, avec un texte déjà lisible en français. */
public final class UpdateException extends Exception {

    public UpdateException(String message) {
        super(message);
    }

    public UpdateException(String message, Throwable cause) {
        super(message, cause);
    }
}
