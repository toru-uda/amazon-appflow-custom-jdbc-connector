// Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
// SPDX-License-Identifier: MIT-0

package org.custom.connector.jdbc;

import com.amazonaws.appflow.custom.connector.model.ImmutableConnectorContext;
import com.amazonaws.appflow.custom.connector.model.credentials.AuthenticationType;
import com.amazonaws.appflow.custom.connector.model.credentials.ImmutableCredentials;
import com.amazonaws.appflow.custom.connector.model.query.ImmutableQueryDataRequest;
import com.amazonaws.appflow.custom.connector.model.query.QueryDataRequest;
import org.custom.connector.jdbc.client.SQLiteClient;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QueryDataRequestTest {
  @Test
  void queriesSqliteDataWithLimitAndOffset() throws Exception {
    Path dbPath = Files.createTempFile("sqlite-query", ".db");
    SQLiteClient client = new SQLiteClient(credentials(dbPath));

    try (Connection connection = client.getConnection(); Statement statement = connection.createStatement()) {
      statement.execute("CREATE TABLE employees (id INTEGER PRIMARY KEY, firstname TEXT, lastname TEXT, email TEXT)");
      statement.execute("INSERT INTO employees (id, firstname, lastname, email) VALUES (1, 'A', 'One', 'a@example.com')");
      statement.execute("INSERT INTO employees (id, firstname, lastname, email) VALUES (2, 'B', 'Two', 'b@example.com')");
      statement.execute("INSERT INTO employees (id, firstname, lastname, email) VALUES (3, 'C', 'Three', 'c@example.com')");
    }

    QueryDataRequest request = ImmutableQueryDataRequest.builder()
      .entityIdentifier("employees")
      .selectedFieldNames(Arrays.asList("id", "firstname", "lastname", "email"))
      .filterExpression("id >= 1")
      .maxResults(2L)
      .nextToken("1")
      .connectorContext(testConnectorContext())
      .build();

    List<String> records = client.queryData(request);

    assertEquals(3L, client.getTotalData(request));
    assertEquals(2, records.size());
    assertTrue(records.get(0).contains("\"id\":\"2\""));
    assertTrue(records.get(1).contains("\"id\":\"3\""));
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
