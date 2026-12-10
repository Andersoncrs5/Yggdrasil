package br.com.anderson.chat.modules.identity.port.out.webauthn;

public class WebauthnVerificationException extends RuntimeException {

    public WebauthnVerificationException(String message, Throwable cause) {
        super(message, cause);
    }
}