package com.fraudgpt.backend.user;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class UserPreferencesSchemaMigration implements ApplicationRunner {

    private final JdbcTemplate jdbcTemplate;

    public UserPreferencesSchemaMigration(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments arguments) {
        jdbcTemplate.execute(
                "alter table users add column if not exists default_model varchar(150)");
        jdbcTemplate.execute(
                "alter table users add column if not exists theme varchar(20)");
        jdbcTemplate.execute(
                "alter table users add column if not exists language varchar(10)");
        jdbcTemplate.execute(
                "alter table users add column if not exists voice_name varchar(150)");
        jdbcTemplate.execute(
                "alter table users add column if not exists hands_free boolean");
        jdbcTemplate.execute(
                "alter table users add column if not exists auto_speak boolean");
        jdbcTemplate.execute(
                "alter table users add column if not exists token_version bigint");

        jdbcTemplate.execute(
                "update users set theme = 'dark' where theme is null");
        jdbcTemplate.execute(
                "update users set language = 'ta-IN' where language is null");
        jdbcTemplate.execute(
                "update users set hands_free = false where hands_free is null");
        jdbcTemplate.execute(
                "update users set auto_speak = false where auto_speak is null");
        jdbcTemplate.execute(
                "update users set token_version = 0 where token_version is null");

        jdbcTemplate.execute(
                "alter table users alter column theme set default 'dark'");
        jdbcTemplate.execute(
                "alter table users alter column theme set not null");
        jdbcTemplate.execute(
                "alter table users alter column language set default 'ta-IN'");
        jdbcTemplate.execute(
                "alter table users alter column language set not null");
        jdbcTemplate.execute(
                "alter table users alter column hands_free set default false");
        jdbcTemplate.execute(
                "alter table users alter column hands_free set not null");
        jdbcTemplate.execute(
                "alter table users alter column auto_speak set default false");
        jdbcTemplate.execute(
                "alter table users alter column auto_speak set not null");
        jdbcTemplate.execute(
                "alter table users alter column token_version set default 0");
        jdbcTemplate.execute(
                "alter table users alter column token_version set not null");
    }
}
