// Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
// SPDX-License-Identifier: MIT-0

package org.custom.connector.jdbc;

import com.amazonaws.appflow.custom.connector.model.ImmutableConnectorContext;
import com.amazonaws.appflow.custom.connector.model.credentials.AuthenticationType;
import com.amazonaws.appflow.custom.connector.model.credentials.ImmutableCredentials;
import com.amazonaws.appflow.custom.connector.model.metadata.DescribeEntityRequest;
import com.amazonaws.appflow.custom.connector.model.metadata.ImmutableDescribeEntityRequest;
import org.custom.connector.jdbc.client.SQLiteClient;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class DescribeEntityRequestTest {
  @Test
  void describesSqliteTableFields() throws Exception {
    Path dbPath = Files.createTempFile("sqlite-describe", ".db");
    SQLiteClient client = new SQLiteClient(credentials(dbPath));

    try (Connection connection = client.getConnection(); Statement statement = connection.createStatement()) {
      statement.execute("CREATE TABLE employees (id INTEGER PRIMARY KEY, firstname TEXT NOT NULL, created_at DATETIME)");
    }

    DescribeEntityRequest req = ImmutableDescribeEntityRequest.builder()
      .entityIdentifier("employees")
      .connectorContext(testConnectorContext())
      .build();

    List<String> fieldNames = client.getFieldDefinitions(req).stream()
      .map(field -> field.fieldName())
      .collect(Collectors.toList());

    assertEquals(List.of("id", "firstname", "created_at"), fieldNames);
    assertTrue(client.getFieldDefinitions(req).stream().anyMatch(field -> field.isPrimaryKey() && field.fieldName().equals("id")));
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
