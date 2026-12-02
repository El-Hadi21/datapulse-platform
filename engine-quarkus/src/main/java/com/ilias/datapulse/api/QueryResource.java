package com.ilias.datapulse.api;

import com.ilias.datapulse.execution.QueryResult;
import com.ilias.datapulse.execution.ReadOnlySqlExecutor;
import com.ilias.datapulse.security.SqlSecurityException;
import com.ilias.datapulse.security.SqlValidationPipeline;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;


@Path("/api/query")
public class QueryResource {
    private final SqlValidationPipeline sqlValidationPipeline;
    private final ReadOnlySqlExecutor readOnlySqlExecutor;

    @Inject
    public QueryResource(SqlValidationPipeline sqlValidationPipeline, ReadOnlySqlExecutor readOnlySqlExecutor){
        this.sqlValidationPipeline=sqlValidationPipeline;
        this.readOnlySqlExecutor=readOnlySqlExecutor;
    }

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Path("/execute")
    public QueryResult executeQuery(QueryRequest request){
        if (request == null) throw new SqlSecurityException("Le corps de la requete est obligatoire. ");
        String sanitizedSql = sqlValidationPipeline.validateAndSanitize(request.sql());
        return readOnlySqlExecutor.execute(sanitizedSql);
    }


}
