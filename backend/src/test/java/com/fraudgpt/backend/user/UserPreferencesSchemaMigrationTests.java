package com.fraudgpt.backend.user;

import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.jdbc.core.JdbcTemplate;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.mockito.Mockito.*;

class UserPreferencesSchemaMigrationTests {

    @Test
    void migrationAddsPreferenceColumnsBackfillsExistingUsersAndEnforcesDefaults() {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        UserPreferencesSchemaMigration migration =
                new UserPreferencesSchemaMigration(jdbcTemplate);

        migration.run(new DefaultApplicationArguments(new String[0]));

        ArgumentCaptor<String> statements = ArgumentCaptor.forClass(String.class);
        verify(jdbcTemplate, times(22)).execute(statements.capture());
        List<String> sql = statements.getAllValues();
        int backfillIndex = sql.indexOf(
                "update users set theme = 'dark' where theme is null");
        int constraintsIndex = sql.indexOf(
                "alter table users alter column theme set not null");
        int tokenBackfillIndex = sql.indexOf(
                "update users set token_version = 0 where token_version is null");
        int tokenNotNullIndex = sql.indexOf(
                "alter table users alter column token_version set not null");
        org.junit.jupiter.api.Assertions.assertTrue(backfillIndex >= 0);
        org.junit.jupiter.api.Assertions.assertTrue(constraintsIndex > backfillIndex);
        org.junit.jupiter.api.Assertions.assertTrue(tokenBackfillIndex >= 0);
        org.junit.jupiter.api.Assertions.assertTrue(tokenNotNullIndex > tokenBackfillIndex);
        verifyNoMoreInteractions(jdbcTemplate);
    }
}
