package io.github.dixitgurv.pgperf.mcp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.SQLException;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import io.github.dixitgurv.pgperf.db.UnsafeQueryException;

class ToolFailureTest {

    @Test
    void translatesUnsafeQuery() {
        assertThatThrownBy(() -> ToolFailure.translate(() -> {
            throw new UnsafeQueryException("writes are forbidden");
        })).isInstanceOf(ToolFailure.class)
                .hasMessageStartingWith("Refused: writes are forbidden");
    }

    @Test
    void translatesReadOnlyAndStatementTimeoutSqlStates() {
        assertThatThrownBy(() -> ToolFailure.translate(() -> {
            throw new DataIntegrityViolationException("failed",
                    new SQLException("cannot write", "25006"));
        })).isInstanceOf(ToolFailure.class)
                .hasMessageContaining("read-only");

        assertThatThrownBy(() -> ToolFailure.translate(() -> {
            throw new DataIntegrityViolationException("failed",
                    new SQLException("canceled", "57014"));
        })).isInstanceOf(ToolFailure.class)
                .hasMessageContaining("statement timeout");

        assertThatThrownBy(() -> ToolFailure.translate(() -> {
            throw new DataIntegrityViolationException("failed",
                    new SQLException("relation is missing", "42P01"));
        })).isInstanceOf(ToolFailure.class)
                .hasMessageContaining("relation is missing");
    }

    @Test
    void translatesConfigurationErrors() {
        assertThatThrownBy(() -> ToolFailure.translate(() -> {
            throw new IllegalStateException("extension missing");
        })).isInstanceOf(ToolFailure.class)
                .hasMessage("extension missing");

        assertThatThrownBy(() -> ToolFailure.translate(() -> {
            throw new IllegalArgumentException("bad limit");
        })).isInstanceOf(ToolFailure.class)
                .hasMessage("bad limit");
    }

    @Test
    void returnsSuccessfulValue() {
        assertThat(ToolFailure.translate(() -> "ok")).isEqualTo("ok");
    }
}
