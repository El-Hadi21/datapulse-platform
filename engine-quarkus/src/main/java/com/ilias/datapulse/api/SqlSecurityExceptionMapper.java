package com.ilias.datapulse.api;

import com.ilias.datapulse.security.SqlSecurityException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;
import org.jboss.logging.Logger;

import java.time.Instant;

@Provider
public class SqlSecurityExceptionMapper implements ExceptionMapper<SqlSecurityException> {

    private static final Logger LOG = Logger.getLogger(SqlSecurityExceptionMapper.class);

    @Override
    public Response toResponse(SqlSecurityException exception) {
        LOG.warnf("[DATAPULSE] SQL security violation: %s", exception.getMessage());
        return Response.status(Response.Status.FORBIDDEN)
                .type(MediaType.APPLICATION_JSON)
                .entity(new ApiError("SQL_SECURITY_VIOLATION", exception.getMessage(), Instant.now()))
                .build();
    }
}