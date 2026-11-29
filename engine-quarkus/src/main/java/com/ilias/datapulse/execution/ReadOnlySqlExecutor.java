package com.ilias.datapulse.execution;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@ApplicationScoped
public class ReadOnlySqlExecutor {

    private static final Logger LOG = Logger.getLogger(ReadOnlySqlExecutor.class);

    private final DataSource dataSource;
    private final int queryTimeoutSeconds;

    @Inject
    public ReadOnlySqlExecutor(
            DataSource dataSource,
            @ConfigProperty(name = "datapulse.execution.timeout-seconds", defaultValue = "10")
            int queryTimeoutSeconds) {
        this.dataSource = dataSource;
        this.queryTimeoutSeconds = queryTimeoutSeconds;
    }

    public QueryResult execute(String sanitizedSql) {
        if (sanitizedSql == null || sanitizedSql.isBlank()) {
            throw new QueryExecutionException("La requete SQL a executer ne peut pas etre vide.");
        }

        long startNanos = System.nanoTime();

        // 1er try-with-resources : garantit la fermeture du Statement puis le retour
        // de la Connection dans le pool Agroal, même en cas d'exception.
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {

            // Couche de protection JDBC en plus du rôle PostgreSQL datapulse_ro
            connection.setReadOnly(true);
            statement.setQueryTimeout(queryTimeoutSeconds);

            // 2e try-with-resources : exécute le SELECT et ferme automatiquement le curseur ResultSet
            try (ResultSet resultSet = statement.executeQuery(sanitizedSql)) {
                List<String> columns = extractColumns(resultSet.getMetaData());
                List<Map<String,Object>> rows = extractRows(resultSet, columns);
                long executionTimeMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos);

                LOG.infof("[DATAPULSE] Requete executee avec succes : %d ligne(s) en %d ms",
                        rows.size(), executionTimeMs);

                return new QueryResult(sanitizedSql, columns, rows, rows.size(), executionTimeMs);
            }

        } catch (SQLException e) {
            LOG.errorf(e, "[DATAPULSE] Erreur SQL lors de l'execution de la requete : %s", sanitizedSql);
            throw new QueryExecutionException("Erreur lors de l'execution SQL : " + e.getMessage(), e);
        }
    }

    private List<String> extractColumns(ResultSetMetaData metaData) throws SQLException {
        int columnCount = metaData.getColumnCount();
        List<String> columns = new ArrayList<>(columnCount);

        // Attention : en JDBC, les indices de colonnes commencent toujours à 1
        for (int i = 1; i <= columnCount; i++) {
            // getColumnLabel respecte les alias SQL (ex: SUM(payment_value) AS gmv -> "gmv")
            columns.add(metaData.getColumnLabel(i));
        }
        return columns;
    }

    private List<Map<String,Object>> extractRows(ResultSet resultSet, List<String> columns) throws SQLException {
        List<Map<String,Object>> rows = new ArrayList<>();
        int columnCount = columns.size();

        // resultSet.next() avance le curseur d'une ligne et retourne false quand il n'y a plus de données
        while (resultSet.next()) {
            // LinkedHashMap conserve l'ordre exact des colonnes tel que retourné par SQL
            Map<String, Object> row = new LinkedHashMap<>(columnCount);
            for (int i = 1; i <= columnCount; i++) {
                row.put(columns.get(i - 1), resultSet.getObject(i));
            }
            // Note : Map.copyOf() refuserait les valeurs SQL NULL ; unmodifiableMap les accepte
            rows.add(Collections.unmodifiableMap(row));
        }
        return rows;
    }
}