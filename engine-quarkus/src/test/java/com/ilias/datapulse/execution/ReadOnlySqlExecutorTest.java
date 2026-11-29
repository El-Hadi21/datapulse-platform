package com.ilias.datapulse.execution;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReadOnlySqlExecutorTest {

    @Mock
    DataSource dataSource;

    @Mock
    Connection connection;

    @Mock
    Statement statement;

    @Mock
    ResultSet resultSet;

    @Mock
    ResultSetMetaData metaData;

    private ReadOnlySqlExecutor executor;

    @BeforeEach
    void setUp() {
        executor = new ReadOnlySqlExecutor(dataSource, 10);
    }

    @Test
    void shouldExecuteQueryAndMapDynamicColumnsRowsAndNullValues() throws SQLException {
        String sql = "SELECT order_status, SUM(payment_value) AS gmv FROM fact_orders GROUP BY order_status LIMIT 100";

        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.createStatement()).thenReturn(statement);
        when(statement.executeQuery(sql)).thenReturn(resultSet);
        when(resultSet.getMetaData()).thenReturn(metaData);

        when(metaData.getColumnCount()).thenReturn(2);
        when(metaData.getColumnLabel(1)).thenReturn("order_status");
        when(metaData.getColumnLabel(2)).thenReturn("gmv");

        when(resultSet.next()).thenReturn(true, true, false);
        when(resultSet.getObject(1)).thenReturn("delivered", "canceled");
        when(resultSet.getObject(2)).thenReturn(15422461.77, null);

        QueryResult result = executor.execute(sql);

        assertEquals(sql, result.executedSql());
        assertEquals(List.of("order_status", "gmv"), result.columns());
        assertEquals(2, result.rowCount());
        assertEquals("delivered", result.rows().get(0).get("order_status"));
        assertEquals(15422461.77, result.rows().get(0).get("gmv"));
        assertEquals("canceled", result.rows().get(1).get("order_status"));
        assertNull(result.rows().get(1).get("gmv"));
        assertTrue(result.executionTimeMs() >= 0);

        verify(connection).setReadOnly(true);
        verify(statement).setQueryTimeout(10);
        verify(resultSet).close();
        verify(statement).close();
        verify(connection).close();
    }

    @Test
    void shouldReturnEmptyRowsWhenResultSetIsEmpty() throws SQLException {
        String sql = "SELECT order_id FROM fact_orders WHERE order_status = 'unknown' LIMIT 100";

        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.createStatement()).thenReturn(statement);
        when(statement.executeQuery(sql)).thenReturn(resultSet);
        when(resultSet.getMetaData()).thenReturn(metaData);
        when(metaData.getColumnCount()).thenReturn(1);
        when(metaData.getColumnLabel(1)).thenReturn("order_id");
        when(resultSet.next()).thenReturn(false);

        QueryResult result = executor.execute(sql);

        assertEquals(List.of("order_id"), result.columns());
        assertTrue(result.rows().isEmpty());
        assertEquals(0, result.rowCount());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\t\n"})
    void shouldRejectNullOrBlankSqlWithoutTouchingDataSource(String invalidSql) {
        assertThrows(QueryExecutionException.class, () -> executor.execute(invalidSql));
        verifyNoInteractions(dataSource);
    }

    @Test
    void shouldWrapSqlExceptionAndStillCloseResources() throws SQLException {
        String sql = "SELECT unknown_column FROM fact_orders LIMIT 100";

        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.createStatement()).thenReturn(statement);
        when(statement.executeQuery(sql)).thenThrow(new SQLException("column \"unknown_column\" does not exist"));

        QueryExecutionException exception = assertThrows(
                QueryExecutionException.class,
                () -> executor.execute(sql)
        );

        assertTrue(exception.getMessage().contains("unknown_column"));
        assertTrue(exception.getCause() instanceof SQLException);
        verify(statement).close();
        verify(connection).close();
    }
}