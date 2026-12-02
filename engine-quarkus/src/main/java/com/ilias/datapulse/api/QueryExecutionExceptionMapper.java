package com.ilias.datapulse.api;
import com.ilias.datapulse.execution.QueryExecutionException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.Provider;
import org.jboss.logging.Logger;

import java.time.Instant;

@Provider
public class QueryExecutionExceptionMapper implements ExceptionMapper<QueryExecutionException> {
    private static final Logger LOG = Logger.getLogger(QueryExecutionExceptionMapper.class);

    @Override
    public Response toResponse(QueryExecutionException exception) {
        LOG.warnf("[DATAPULSE] SQL query error: %s", exception.getMessage());
        return Response.status(Response.Status.BAD_REQUEST)
                .type(MediaType.APPLICATION_JSON)
                .entity(new ApiError("QUERY_EXECUTION_ERROR", exception.getMessage(), Instant.now()))
                .build();
    }
}
