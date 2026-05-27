// Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
// SPDX-License-Identifier: MIT-0

package org.custom.connector.jdbc;

import org.custom.connector.jdbc.client.SQLiteClient;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ValidateCredentialsRequestTest {
  @Test
  void opensConnectionForSqliteDatabasePath() throws Exception {
    Path dbPath = Files.createTempFile("sqlite-validate", ".db");
    SQLiteClient client = new SQLiteClient(credentials(dbPath));

    assertDoesNotThrow(() -> {
      try (Connection ignored = client.getConnection()) {
      }
    });
  }

  @Test
  void rejectsMissingDatabasePath() {
    SQLiteClient client = new SQLiteClient(new HashMap<>());

    assertThrows(SQLException.class, client::getConnection);
  }

  private Map<String, String> credentials(final Path dbPath) {
    Map<String, String> creds = new HashMap<>();
    creds.put("driver", "sqlite");
    creds.put("database", dbPath.toString());
    return creds;
  }
}
