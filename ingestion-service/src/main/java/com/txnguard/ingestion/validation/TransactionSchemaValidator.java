
package com.txnguard.ingestion.validation;

import com.networknt.schema.Error;
import com.networknt.schema.InputFormat;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Component
public class TransactionSchemaValidator {

    private static final String SCHEMA_PATH =
            "schema/transaction-raw.schema.json";

    private final Schema schema;

    public TransactionSchemaValidator() {
        try {
            ClassPathResource resource =
                    new ClassPathResource(SCHEMA_PATH);

            String schemaJson;

            try (InputStream inputStream = resource.getInputStream()) {
                schemaJson = new String(
                        inputStream.readAllBytes(),
                        StandardCharsets.UTF_8
                );
            }

            SchemaRegistry schemaRegistry =
                    SchemaRegistry.withDefaultDialect(
                            SpecificationVersion.DRAFT_2020_12
                    );

            this.schema = schemaRegistry.getSchema(
                    schemaJson,
                    InputFormat.JSON
            );

            this.schema.initializeValidators();

        } catch (IOException ex) {
            throw new IllegalStateException(
                    "Could not load transaction JSON schema: "
                            + SCHEMA_PATH,
                    ex
            );
        }
    }

    public List<String> validate(String jsonPayload) {
        List<Error> errors = schema.validate(
                jsonPayload,
                InputFormat.JSON,
                executionContext -> executionContext.executionConfig(
                        executeConfig ->
                                executeConfig.formatAssertionsEnabled(true)
                )
        );

        return errors.stream()
                .map(Error::getMessage)
                .toList();
    }
}
