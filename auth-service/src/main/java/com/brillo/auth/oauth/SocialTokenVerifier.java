package com.brillo.auth.oauth;

public interface SocialTokenVerifier {

    String provider();

    SocialIdentity verify(String idToken, String nonce);
}
