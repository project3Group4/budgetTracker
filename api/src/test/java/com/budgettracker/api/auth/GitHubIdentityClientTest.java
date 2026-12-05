package com.budgettracker.api.auth;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GitHubIdentityClientTest {
    private MockRestServiceServer server;
    private GitHubIdentityClient githubIdentityClient;

    @BeforeEach
    void setUp() {
        // create a RestClient builder that can be connected to a mock server
        RestClient.Builder builder = RestClient.builder();

        // create the mock server used to imitate GitHub responses
        server = MockRestServiceServer.bindTo(builder).build();

        // create the GitHub client with fake credentials for testing
        githubIdentityClient = new GitHubIdentityClient(
                builder,
                "test-client-id",
                "test-client-secret"
        );
    }

    // checks that github identity is returned with the verified primary email.
    @Test
    void returnsGitHubIdentityUsingVerifiedPrimaryEmail() {
        // tell the mock server what GitHub should return when exchanging the code
        server.expect(requestTo(
                        "https://github.com/login/oauth/access_token"
                ))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess(
                        "{\"access_token\":\"test-access-token\"}",
                        MediaType.APPLICATION_JSON
                ));

        // tell the mock server what GitHub should return for the user's profile
        server.expect(requestTo("https://api.github.com/user"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(
                        "{\"id\":42,\"login\":\"octocat\"}",
                        MediaType.APPLICATION_JSON
                ));

        // tell the mock server what GitHub should return for the user's emails
        server.expect(requestTo("https://api.github.com/user/emails"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(
                        """
                        [
                          {"email":"not-verified@example.com","primary":true,"verified":false},
                          {"email":"verified@example.com","primary":true,"verified":true}
                        ]
                        """,
                        MediaType.APPLICATION_JSON
                ));

        // exchange the authorization code for the verified GitHub identity
        GitHubIdentityClient.VerifiedGitHubUser result =
                githubIdentityClient.exchangeCodeForIdentity(
                        new GitHubAuthRequest(
                                "test-code",
                                "test-verifier",
                                "http://localhost:8081/auth"
                        )
                );

        // confirm that GitHub's user ID was returned
        assertEquals("42", result.providerUserId());

        // confirm that GitHub's username was returned
        assertEquals("octocat", result.username());

        // confirm that the verified primary email was returned
        assertEquals("verified@example.com", result.email());

        // confirm that all expected GitHub requests were made
        server.verify();
    }

    // checks that sign-in is rejected when github has no verified primary email.
    @Test
    void rejectsGitHubAccountWithoutVerifiedPrimaryEmail() {
        // mock a successful authorization-code exchange
        server.expect(requestTo(
                        "https://github.com/login/oauth/access_token"
                ))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess(
                        "{\"access_token\":\"test-access-token\"}",
                        MediaType.APPLICATION_JSON
                ));

        // mock a valid GitHub user profile
        server.expect(requestTo("https://api.github.com/user"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(
                        "{\"id\":42,\"login\":\"octocat\"}",
                        MediaType.APPLICATION_JSON
                ));

        // mock an email list without a verified primary email
        server.expect(requestTo("https://api.github.com/user/emails"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(
                        """
                        [
                          {"email":"not-verified@example.com","primary":true,"verified":false}
                        ]
                        """,
                        MediaType.APPLICATION_JSON
                ));

        // confirm that the GitHub login is rejected
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> githubIdentityClient.exchangeCodeForIdentity(
                        new GitHubAuthRequest(
                                "test-code",
                                "test-verifier",
                                "http://localhost:8081/auth"
                        )
                )
        );

        // confirm that the client returns an unauthorized response
        assertEquals(
                HttpStatus.UNAUTHORIZED,
                exception.getStatusCode()
        );

        // confirm that the error explains that a verified primary email is needed
        assertTrue(
                exception.getReason().contains("verified primary email")
        );

        // confirm that all expected GitHub requests were made
        server.verify();
    }

    // checks that github sign-in is rejected when code exchange returns no access token.
    @Test
    void rejectsGitHubWhenCodeExchangeReturnsNoAccessToken() {
        // tell the mock server that github rejected the authorization code
        server.expect(requestTo("https://github.com/login/oauth/access_token"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess(
                        "{\"error\":\"bad_verification_code\"}",
                        MediaType.APPLICATION_JSON
                ));

        // confirm that the invalid code is rejected
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> githubIdentityClient.exchangeCodeForIdentity(
                        new GitHubAuthRequest(
                                "invalid-code",
                                "test-verifier",
                                "app://auth"
                        )
                )
        );

        // confirm that the client returns an unauthorized response
        assertEquals(
                HttpStatus.UNAUTHORIZED,
                exception.getStatusCode()
        );

        // confirm that the error message explains the sign-in failed
        assertTrue(
                exception.getReason().contains("valid account")
        );

        // confirm that the expected github request was made
        server.verify();
    }
}