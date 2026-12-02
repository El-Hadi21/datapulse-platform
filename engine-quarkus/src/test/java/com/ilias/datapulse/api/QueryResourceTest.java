package com.ilias.datapulse.api;

import com.ilias.datapulse.execution.QueryExecutionException;
import com.ilias.datapulse.execution.QueryResult;
import com.ilias.datapulse.execution.ReadOnlySqlExecutor;
import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@QuarkusTest
class QueryResourceTest {

    @InjectMock
    ReadOnlySqlExecutor readOnlySqlExecutor;

    @Test
    void shouldValidateRewriteAndExecuteValidQuery() {
        String rawSql = "SELECT order_status, COUNT(*) AS total FROM fact_orders GROUP BY order_status";
        String expectedSanitizedSql = "SELECT order_status, COUNT(*) AS total FROM fact_orders GROUP BY order_status LIMIT 100";

        QueryResult mockResult = new QueryResult(
                expectedSanitizedSql,
                List.of("order_status", "total"),
                List.of(Map.of("order_status", "delivered", "total", 96478)),
                1,
                12L
        );

        when(readOnlySqlExecutor.execute(anyString())).thenReturn(mockResult);

        given()
                .contentType(ContentType.JSON)
                .body(new QueryRequest(rawSql))
                .when()
                .post("/api/query/execute")
                .then()
                .statusCode(200)
                .contentType(ContentType.JSON)
                .body("executedSql", equalTo(expectedSanitizedSql))
                .body("rowCount", equalTo(1))
                .body("columns[0]", equalTo("order_status"))
                .body("rows[0].order_status", equalTo("delivered"))
                .body("rows[0].total", equalTo(96478));

        // Prouve que c'est bien la requete reecrite avec LIMIT 100 qui a ete envoyee a JDBC
        verify(readOnlySqlExecutor).execute(argThat(sql -> sql.toUpperCase().endsWith("LIMIT 100")));
    }

    @Test
    void shouldReturn403WhenSecurityRuleIsViolated() {
        given()
                .contentType(ContentType.JSON)
                .body(new QueryRequest("DROP TABLE fact_orders"))
                .when()
                .post("/api/query/execute")
                .then()
                .statusCode(403)
                .contentType(ContentType.JSON)
                .body("errorCode", equalTo("SQL_SECURITY_VIOLATION"))
                .body("message", notNullValue())
                .body("timestamp", notNullValue());

        verifyNoInteractions(readOnlySqlExecutor);
    }

    @Test
    void shouldReturn403WhenRequestBodyIsMissing() {
        given()
                .contentType(ContentType.JSON)
                .when()
                .post("/api/query/execute")
                .then()
                .statusCode(403)
                .contentType(ContentType.JSON)
                .body("errorCode", equalTo("SQL_SECURITY_VIOLATION"));

        verifyNoInteractions(readOnlySqlExecutor);
    }

    @Test
    void shouldReturn400WhenDatabaseExecutionFails() {
        when(readOnlySqlExecutor.execute(anyString()))
                .thenThrow(new QueryExecutionException("column \"fake_col\" does not exist"));

        given()
                .contentType(ContentType.JSON)
                .body(new QueryRequest("SELECT fake_col FROM fact_orders"))
                .when()
                .post("/api/query/execute")
                .then()
                .statusCode(400)
                .contentType(ContentType.JSON)
                .body("errorCode", equalTo("QUERY_EXECUTION_ERROR"))
                .body("message", equalTo("column \"fake_col\" does not exist"))
                .body("timestamp", notNullValue());
    }
}