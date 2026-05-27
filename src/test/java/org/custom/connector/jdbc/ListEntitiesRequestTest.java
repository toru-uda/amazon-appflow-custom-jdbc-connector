// Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
// SPDX-License-Identifier: MIT-0

package org.custom.connector.jdbc;

import com.amazonaws.appflow.custom.connector.model.ImmutableConnectorContext;
import com.amazonaws.appflow.custom.connector.model.credentials.AuthenticationType;
import com.amazonaws.appflow.custom.connector.model.credentials.ImmutableCredentials;
import com.amazonaws.appflow.custom.connector.model.metadata.ImmutableListEntitiesRequest;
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

public class ListEntitiesRequestTest {
  @Test
  void listsSqliteTables() throws Exception {
    Path dbPath = Files.createTempFile("sqlite-entities", ".db");
    SQLiteClient client = new SQLiteClient(credentials(dbPath));

    try (Connection connection = client.getConnection(); Statement statement = connection.createStatement()) {
      statement.execute("CREATE TABLE employees (id INTEGER PRIMARY KEY, firstname TEXT)");
    }

    List<String> entityNames = client.getEntities(ImmutableListEntitiesRequest.builder()
      .connectorContext(testConnectorContext())
      .build())
      .stream()
      .map(entity -> entity.entityIdentifier())
      .collect(Collectors.toList());

    assertTrue(entityNames.contains("employees"));
    assertEquals(1, entityNames.size());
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
