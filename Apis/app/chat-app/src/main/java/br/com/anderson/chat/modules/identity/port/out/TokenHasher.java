package br.com.anderson.chat.modules.identity.port.out;

public interface TokenHasher {

    byte[] hash(String rawToken);
}