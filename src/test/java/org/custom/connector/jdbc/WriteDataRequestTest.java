// Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
// SPDX-License-Identifier: MIT-0

package org.custom.connector.jdbc;

import com.amazonaws.appflow.custom.connector.model.ImmutableConnectorContext;
import com.amazonaws.appflow.custom.connector.model.credentials.AuthenticationType;
import com.amazonaws.appflow.custom.connector.model.credentials.ImmutableCredentials;
import com.amazonaws.appflow.custom.connector.model.write.ImmutableWriteDataRequest;
import com.amazonaws.appflow.custom.connector.model.write.WriteDataRequest;
import com.amazonaws.appflow.custom.connector.model.write.WriteOperationType;
import org.custom.connector.jdbc.client.SQLiteClient;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class WriteDataRequestTest {
  @Test
  void writesSqliteInsertUpdateAndUpsert() throws Exception {
    Path dbPath = Files.createTempFile("sqlite-write", ".db");
    SQLiteClient client = new SQLiteClient(credentials(dbPath));

    try (Connection connection = client.getConnection(); Statement statement = connection.createStatement()) {
      statement.execute("CREATE TABLE employees_backup (id INTEGER PRIMARY KEY, firstname TEXT, lastname TEXT, age TEXT, email TEXT)");
    }

    WriteDataRequest insertRequest = ImmutableWriteDataRequest.builder()
      .entityIdentifier("employees_backup")
      .idFieldNames(Collections.singletonList("id"))
      .operation(WriteOperationType.INSERT)
      .allOrNone(true)
      .records(Collections.singletonList("{\"id\":\"1\",\"firstname\":\"Sophie\",\"lastname\":\"Oldham\",\"age\":\"11\",\"email\":\"\"}"))
      .connectorContext(testConnectorContext())
      .build();
    client.writeData(insertRequest);

    WriteDataRequest updateRequest = ImmutableWriteDataRequest.builder()
      .entityIdentifier("employees_backup")
      .idFieldNames(Collections.singletonList("id"))
      .operation(WriteOperationType.UPDATE)
      .allOrNone(true)
      .records(Collections.singletonList("{\"id\":\"1\",\"firstname\":\"Sophia\",\"lastname\":\"Oldham\",\"age\":\"12\",\"email\":\"\"}"))
      .connectorContext(testConnectorContext())
      .build();
    client.writeData(updateRequest);

    WriteDataRequest upsertRequest = ImmutableWriteDataRequest.builder()
      .entityIdentifier("employees_backup")
      .idFieldNames(Collections.singletonList("id"))
      .operation(WriteOperationType.UPSERT)
      .allOrNone(true)
      .records(List.of(
        "{\"id\":\"1\",\"firstname\":\"Sophia\",\"lastname\":\"Stone\",\"age\":\"12\",\"email\":\"\"}",
        "{\"id\":\"2\",\"firstname\":\"Augustina\",\"lastname\":\"Reevey\",\"age\":\"4\",\"email\":\"\"}"
      ))
      .connectorContext(testConnectorContext())
      .build();
    client.writeData(upsertRequest);

    try (Connection connection = client.getConnection();
         Statement statement = connection.createStatement();
         ResultSet resultSet = statement.executeQuery("SELECT id, firstname, lastname FROM employees_backup ORDER BY id")) {
      resultSet.next();
      assertEquals(1, resultSet.getInt("id"));
      assertEquals("Sophia", resultSet.getString("firstname"));
      assertEquals("Stone", resultSet.getString("lastname"));

      resultSet.next();
      assertEquals(2, resultSet.getInt("id"));
      assertEquals("Augustina", resultSet.getString("firstname"));
      assertEquals("Reevey", resultSet.getString("lastname"));
    }
  }

  private Map<String, String> credentials(final Path dbPath) {
    Map<String, String> creds = new HashMap<>();
    creds.put("driver", "sqlite");
    creds.put("database", dbPath.toString());
    return creds;
  }

  private com.amazonaws.appflow.custom.connector.model.ConnectorContext testConnectorContext() {
    return ImmutableConnectorContext.builder()
      .apiVersion("v1")
      .credentials(
        ImmutableCredentials.builder()
          .authenticationType(AuthenticationType.CustomAuth)
          .secretArn("arn:aws:secretsmanager:us-east-1:123456789012:secret:test")
          .build())
      .build();
  }
}
