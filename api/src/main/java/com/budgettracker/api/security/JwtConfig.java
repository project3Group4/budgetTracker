package com.budgettracker.api.security;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.budgettracker.api.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.util.Base64;

@Configuration
public class JwtConfig {
    private static final MacAlgorithm APP_JWT_ALGORITHM = MacAlgorithm.HS256;
    private static final String HMAC_KEY_ALGORITHM = "HmacSHA256";

    /**
     * turns the private key from the environment into a form java can use.
     */
    @Bean
    SecretKey appJwtKey(
            @Value("${app.jwt.secret-base64}") String secretBase64) {
        byte[] keyBytes = Base64.getDecoder().decode(secretBase64);
        return new SecretKeySpec(keyBytes, HMAC_KEY_ALGORITHM);
    }

    /**
     * checks that tokens came from this api and have not expired.
     * also checks that the user associated with the token still exists.
     */
    @Bean
    JwtDecoder jwtDecoder(
            SecretKey appJwtKey,
            @Value("${app.jwt.issuer}") String issuer,
            UserRepository userRepository) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder
                .withSecretKey(appJwtKey)
                .macAlgorithm(APP_JWT_ALGORITHM)
                .build();

        OAuth2TokenValidator<Jwt> userValidator = jwt -> {
            try {
                Long userId = Long.valueOf(jwt.getSubject());

                if (userRepository.existsById(userId)) {
                    return OAuth2TokenValidatorResult.success();
                }
            } catch (NumberFormatException e) {
                // reject tokens with invalid user ids.
            }

            return OAuth2TokenValidatorResult.failure(
                    new OAuth2Error(
                            "invalid_token",
                            "User does not exist",
                            null));
        };

        decoder.setJwtValidator(
                new DelegatingOAuth2TokenValidator<>(
                        JwtValidators.createDefaultWithIssuer(issuer),
                        userValidator));
        return decoder;
    }

    /**
     * gives the api a way to sign the tokens it creates for users.
     */
    @Bean
    JwtEncoder jwtEncoder(SecretKey appJwtKey) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(appJwtKey));
    }
}